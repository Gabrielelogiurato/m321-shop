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

    @BeforeEach
    void setUp() {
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
