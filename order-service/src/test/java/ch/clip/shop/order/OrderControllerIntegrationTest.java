package ch.clip.shop.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.client.WireMock;
import com.github.tomakehurst.wiremock.core.WireMockConfiguration;
import java.time.Duration;
import java.util.Map;
import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import org.springframework.kafka.core.DefaultKafkaConsumerFactory;
import org.springframework.kafka.test.EmbeddedKafkaBroker;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.kafka.test.utils.KafkaTestUtils;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;

/**
 * Controller, Service, Repository, eine echte PostgreSQL und ein echtes
 * Kafka zusammen.
 *
 * <p>Der cart-service wird von WireMock gespielt. So schlägt dieser Test
 * fehl, wenn <i>mein</i> Code kaputt ist, und nicht, wenn Gabrieles Service
 * gerade nicht läuft.</p>
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@EmbeddedKafka(partitions = 1, topics = OrderEventPublisher.TOPIC)
class OrderControllerIntegrationTest {

    static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>("postgres:16-alpine");
    static final WireMockServer CART_SERVICE =
            new WireMockServer(WireMockConfiguration.options().dynamicPort());

    static {
        POSTGRES.start();
        CART_SERVICE.start();
    }

    @DynamicPropertySource
    static void umgebung(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("spring.cloud.discovery.client.simple.instances.cart-service[0].uri",
                () -> "http://localhost:" + CART_SERVICE.port());
    }

    @AfterAll
    static void aufraeumen() {
        CART_SERVICE.stop();
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper json;

    @Autowired
    private OrderRepository repository;

    @Autowired
    private EmbeddedKafkaBroker broker;

    @Autowired
    private CircuitBreakerRegistry circuitBreakerRegistry;

    @BeforeEach
    void setUp() {
        // Jeder Test startet mit geschlossenem Kreis. Ohne das Zuruecksetzen
        // nimmt ein Test, der den cart-service absichtlich ins Leere laufen
        // laesst, alle folgenden mit: Der Kreis bliebe offen und sie bekaemen
        // 503, ohne dass an ihnen etwas kaputt waere.
        circuitBreakerRegistry.circuitBreaker("cart-service-cb").reset();

        repository.deleteAll();
        CART_SERVICE.resetAll();
        warenkorbEnthaelt("""
                {"userId":"anna","items":[
                  {"productId":1,"productName":"Kabel","unitPrice":12.90,"quantity":2,"subtotal":25.80},
                  {"productId":2,"productName":"Adapter","unitPrice":24.00,"quantity":1,"subtotal":24.00}
                ],"total":49.80}
                """);
        CART_SERVICE.stubFor(WireMock.delete(WireMock.urlEqualTo("/carts/anna"))
                .willReturn(WireMock.aResponse().withStatus(204)));
    }

    private void warenkorbEnthaelt(String koerper) {
        CART_SERVICE.stubFor(WireMock.get(WireMock.urlEqualTo("/carts/anna"))
                .willReturn(WireMock.aResponse().withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody(koerper)));
    }

    private Long bestellen() throws Exception {
        String antwort = mockMvc.perform(post("/orders").header("X-User-Id", "anna"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return json.readTree(antwort).get("id").asLong();
    }

    @Test
    @DisplayName("Eine Bestellung entsteht, landet in der Datenbank und als Ereignis in Kafka")
    void bestellungLandetInDatenbankUndKafka() throws Exception {
        mockMvc.perform(post("/orders").header("X-User-Id", "anna"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.total").value(49.80))
                .andExpect(jsonPath("$.status").value("NEU"))
                .andExpect(jsonPath("$.items.length()").value(2));

        assertThat(repository.count()).isEqualTo(1);

        try (Consumer<String, String> mithoerer = testHoerer()) {
            broker.consumeFromAnEmbeddedTopic(mithoerer, OrderEventPublisher.TOPIC);
            ConsumerRecord<String, String> nachricht =
                    KafkaTestUtils.getSingleRecord(mithoerer, OrderEventPublisher.TOPIC,
                            Duration.ofSeconds(10));

            assertThat(nachricht.value()).contains("\"userId\":\"anna\"");
            assertThat(nachricht.value()).contains("\"productId\":1");
            assertThat(nachricht.value()).contains("\"quantity\":2");
        }
    }

    private Consumer<String, String> testHoerer() {
        Map<String, Object> einstellungen =
                KafkaTestUtils.consumerProps("test-mithoerer", "true", broker);
        return new DefaultKafkaConsumerFactory<>(einstellungen,
                new StringDeserializer(), new StringDeserializer()).createConsumer();
    }

    @Test
    @DisplayName("Nach der Bestellung wird der Warenkorb geleert")
    void leertDenWarenkorb() throws Exception {
        bestellen();

        CART_SERVICE.verify(1, WireMock.deleteRequestedFor(WireMock.urlEqualTo("/carts/anna")));
    }

    @Test
    @DisplayName("Ein leerer Warenkorb liefert 400 und erzeugt keine Bestellung")
    void leererWarenkorbLiefert400() throws Exception {
        warenkorbEnthaelt("{\"userId\":\"anna\",\"items\":[],\"total\":0.00}");

        mockMvc.perform(post("/orders").header("X-User-Id", "anna"))
                .andExpect(status().isBadRequest());

        assertThat(repository.count()).isZero();
    }

    @Test
    @DisplayName("Ohne die Kopfzeile X-User-Id ist die Anfrage ungültig")
    void ohneKopfzeileUngueltig() throws Exception {
        mockMvc.perform(post("/orders")).andExpect(status().isBadRequest());

        assertThat(repository.count()).isZero();
    }

    @Test
    @DisplayName("Eine fremde Bestellung liefert 403, die eigene 200")
    void fremdeBestellungLiefert403() throws Exception {
        Long id = bestellen();

        mockMvc.perform(get("/orders/" + id).header("X-User-Id", "bruno"))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/orders/" + id).header("X-User-Id", "anna"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value("anna"));
    }

    @Test
    @DisplayName("Eine unbekannte Bestell-Id liefert 404")
    void unbekannteIdLiefert404() throws Exception {
        mockMvc.perform(get("/orders/9999").header("X-User-Id", "anna"))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Ein erlaubter Statuswechsel wird gespeichert, ein unerlaubter liefert 400")
    void statuswechsel() throws Exception {
        Long id = bestellen();

        mockMvc.perform(put("/orders/" + id + "/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"BEZAHLT\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("BEZAHLT"));

        mockMvc.perform(put("/orders/" + id + "/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"NEU\"}"))
                .andExpect(status().isBadRequest());

        assertThat(repository.findById(id).orElseThrow().getStatus())
                .isEqualTo(OrderStatus.BEZAHLT);
    }

    // --- Geschuetzte Endpunkte (Woche 15) ---

    @Test
    @DisplayName("Wer bestellt, steht in der Kopfzeile — ein Name im Körper wird ignoriert")
    void benutzerKommtAusDerKopfzeileNichtAusDemKoerper() throws Exception {
        // Jemand versucht, über den Körper eine fremde Identität
        // unterzuschieben. Der Controller liest den Körper beim Anlegen gar
        // nicht — die Bestellung gehört der Person aus der Kopfzeile.
        String antwort = mockMvc.perform(post("/orders")
                        .header("X-User-Id", "anna")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userId\":\"bruno\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.userId").value("anna"))
                .andReturn().getResponse().getContentAsString();

        Long id = json.readTree(antwort).get("id").asLong();
        assertThat(repository.findById(id).orElseThrow().getUserId()).isEqualTo("anna");
    }

    @Test
    @DisplayName("Eine leere X-User-Id liefert 400 und fragt den Warenkorb gar nicht erst")
    void leereKopfzeileLegtNichtsAn() throws Exception {
        mockMvc.perform(post("/orders").header("X-User-Id", ""))
                .andExpect(status().isBadRequest());

        assertThat(repository.count()).isZero();
        // Der cart-service darf gar nicht erst aufgerufen werden: Ein leerer
        // Name wuerde dort ins Leere laufen und im schlimmsten Fall den
        // Circuit Breaker oeffnen.
        CART_SERVICE.verify(0, WireMock.getRequestedFor(WireMock.anyUrl()));
    }

    @Test
    @DisplayName("Eine X-User-Id aus Leerzeichen zählt ebenfalls nicht")
    void nurLeerzeichenZaehltNicht() throws Exception {
        mockMvc.perform(post("/orders").header("X-User-Id", "   "))
                .andExpect(status().isBadRequest());

        assertThat(repository.count()).isZero();
    }

    @Test
    @DisplayName("Die eigenen Bestellungen hängen allein an der Kopfzeile")
    void eigeneBestellungenHaengenAnDerKopfzeile() throws Exception {
        bestellen();

        // Dieselbe Anfrage, nur mit anderer Kopfzeile: Bruno sieht nichts.
        mockMvc.perform(get("/orders").header("X-User-Id", "bruno"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));

        mockMvc.perform(get("/orders").header("X-User-Id", "anna"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    @DisplayName("Auch das Lesen einer einzelnen Bestellung prüft die Kopfzeile")
    void einzelneBestellungPrueftDieKopfzeile() throws Exception {
        Long id = bestellen();

        mockMvc.perform(get("/orders/" + id).header("X-User-Id", "bruno"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        // 403, nicht 404: Die Bestellung gibt es, sie gehoert nur jemand
        // anderem. Ein 404 waere hier sogar unehrlich.
        mockMvc.perform(get("/orders/" + id).header("X-User-Id", "anna"))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("Ohne Kopfzeile ist auch das Lesen nicht möglich")
    void ohneKopfzeileKeinLesen() throws Exception {
        Long id = bestellen();

        mockMvc.perform(get("/orders/" + id)).andExpect(status().isBadRequest());
        mockMvc.perform(get("/orders")).andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Aufgelistet werden nur die eigenen Bestellungen")
    void listetNurEigeneBestellungen() throws Exception {
        bestellen();
        bestellen();

        mockMvc.perform(get("/orders").header("X-User-Id", "anna"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));

        mockMvc.perform(get("/orders").header("X-User-Id", "bruno"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }
}
