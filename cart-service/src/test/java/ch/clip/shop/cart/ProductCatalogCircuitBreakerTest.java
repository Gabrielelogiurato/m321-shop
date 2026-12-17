package ch.clip.shop.cart;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.client.WireMock;
import com.github.tomakehurst.wiremock.core.WireMockConfiguration;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.MongoDBContainer;

/**
 * Der Fehlerfall: Was passiert, wenn der product-service ausfällt?
 *
 * <p>WireMock spielt einen Katalog, der durchgehend mit 500 antwortet. Der
 * Test prüft dreierlei: Der Fallback liefert 503 statt eines erfundenen
 * Preises, der Kreis wechselt nach OPEN, und danach geht <b>gar kein</b>
 * Aufruf mehr hinaus. Der letzte Punkt ist der eigentliche Zweck eines
 * Circuit Breakers — ohne ihn würde jeder Aufruf weiterhin in die
 * Zeitüberschreitung laufen.</p>
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ProductCatalogCircuitBreakerTest {

    static final MongoDBContainer MONGO = new MongoDBContainer("mongo:7");
    static final WireMockServer PRODUCT_SERVICE =
            new WireMockServer(WireMockConfiguration.options().dynamicPort());

    static {
        MONGO.start();
        PRODUCT_SERVICE.start();
    }

    @DynamicPropertySource
    static void umgebung(DynamicPropertyRegistry registry) {
        registry.add("spring.data.mongodb.uri", MONGO::getReplicaSetUrl);
        registry.add("spring.cloud.discovery.client.simple.instances.product-service[0].uri",
                () -> "http://localhost:" + PRODUCT_SERVICE.port());
    }

    @AfterAll
    static void aufraeumen() {
        PRODUCT_SERVICE.stop();
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private CircuitBreakerRegistry registry;

    private CircuitBreaker kreis() {
        return registry.circuitBreaker("product-service-cb");
    }

    @BeforeEach
    void setUp() {
        PRODUCT_SERVICE.resetAll();
        // Jeder Test startet mit geschlossenem Kreis und leerer Statistik.
        kreis().reset();
    }

    private String position(long productId, int menge) {
        return """
               {"productId":%d,"quantity":%d}
               """.formatted(productId, menge);
    }

    @Test
    @DisplayName("Fällt der Katalog aus, antwortet der Fallback mit 503 statt mit einem Ersatzpreis")
    void fallbackLiefert503() throws Exception {
        PRODUCT_SERVICE.stubFor(WireMock.get(WireMock.urlEqualTo("/products/1"))
                .willReturn(WireMock.aResponse().withStatus(500)));

        mockMvc.perform(post("/carts/anna/items").contentType(MediaType.APPLICATION_JSON)
                        .content(position(1L, 1)))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.status").value(503))
                .andExpect(jsonPath("$.message")
                        .value(org.hamcrest.Matchers.containsString("nicht erreichbar")));
    }

    @Test
    @DisplayName("Nach zwei Fehlern ist der Kreis offen und es geht kein Aufruf mehr hinaus")
    void oeffnetDenKreisUndSpartWeitereAufrufe() throws Exception {
        PRODUCT_SERVICE.stubFor(WireMock.get(WireMock.urlEqualTo("/products/1"))
                .willReturn(WireMock.aResponse().withStatus(500)));

        // Die ersten beiden Aufrufe gehen hinaus und schlagen fehl.
        for (int versuch = 0; versuch < 2; versuch++) {
            mockMvc.perform(post("/carts/anna/items").contentType(MediaType.APPLICATION_JSON)
                            .content(position(1L, 1)))
                    .andExpect(status().isServiceUnavailable());
        }

        assertThat(kreis().getState()).isEqualTo(CircuitBreaker.State.OPEN);

        // Der dritte Aufruf wird gar nicht mehr durchgelassen.
        mockMvc.perform(post("/carts/anna/items").contentType(MediaType.APPLICATION_JSON)
                        .content(position(1L, 1)))
                .andExpect(status().isServiceUnavailable());

        // Der Beweis: WireMock hat genau zwei Anfragen gesehen, obwohl
        // dreimal aufgerufen wurde.
        PRODUCT_SERVICE.verify(2,
                WireMock.getRequestedFor(WireMock.urlEqualTo("/products/1")));
        assertThat(kreis().getMetrics().getNumberOfNotPermittedCalls()).isEqualTo(1);
    }

    @Test
    @DisplayName("Ein unbekanntes Produkt öffnet den Kreis nicht")
    void unbekanntesProduktOeffnetDenKreisNicht() throws Exception {
        PRODUCT_SERVICE.stubFor(WireMock.get(WireMock.urlEqualTo("/products/99"))
                .willReturn(WireMock.aResponse().withStatus(404)));

        for (int versuch = 0; versuch < 4; versuch++) {
            mockMvc.perform(post("/carts/anna/items").contentType(MediaType.APPLICATION_JSON)
                            .content(position(99L, 1)))
                    .andExpect(status().isNotFound());
        }

        // Tippfehler in Produkt-Ids dürfen den Katalog nicht lahmlegen.
        assertThat(kreis().getState()).isEqualTo(CircuitBreaker.State.CLOSED);
    }
}
