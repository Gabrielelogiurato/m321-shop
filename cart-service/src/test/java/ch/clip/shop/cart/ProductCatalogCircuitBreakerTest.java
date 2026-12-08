package ch.clip.shop.cart;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.options;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.github.tomakehurst.wiremock.WireMockServer;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.MongoDBContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Fehlerfall-Test: Was passiert, wenn der product-service ausfaellt?
 *
 * <p>Im Testprofil oeffnet der Kreis bereits nach zwei fehlgeschlagenen
 * Aufrufen. Geprueft wird dreierlei: der Fallback antwortet mit 503, der
 * Warenkorb bleibt unveraendert, und nach dem Oeffnen geht gar kein Aufruf
 * mehr an den product-service hinaus.</p>
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Testcontainers
class ProductCatalogCircuitBreakerTest {

    @Container
    @ServiceConnection
    static MongoDBContainer mongo = new MongoDBContainer("mongo:7");

    static final WireMockServer PRODUCT_SERVICE = new WireMockServer(options().dynamicPort());

    static {
        PRODUCT_SERVICE.start();
    }

    @DynamicPropertySource
    static void produktKatalogAufWireMockZeigen(DynamicPropertyRegistry registry) {
        registry.add("shop.product-service.url", () -> "http://localhost:" + PRODUCT_SERVICE.port());
    }

    @AfterAll
    static void wireMockStoppen() {
        PRODUCT_SERVICE.stop();
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private CartRepository repository;

    @Autowired
    private CircuitBreakerRegistry circuitBreakerRegistry;

    @BeforeEach
    void vorbereiten() {
        repository.deleteAll();
        PRODUCT_SERVICE.resetAll();
        // Jeder Test startet mit einem geschlossenen Kreis.
        circuitBreakerRegistry.circuitBreaker("product-service-cb").reset();
    }

    @Test
    @DisplayName("Faellt der product-service aus, antwortet der Fallback mit 503 und der Kreis oeffnet")
    void oeffnetDenKreisUndAntwortetMitFallback() throws Exception {
        PRODUCT_SERVICE.stubFor(get(urlEqualTo("/products/1"))
                .willReturn(aResponse().withStatus(500)));

        // Zwei Aufrufe reichen im Testprofil, um den Kreis zu oeffnen.
        warenkorbAufruf().andExpect(status().isServiceUnavailable());
        warenkorbAufruf().andExpect(status().isServiceUnavailable());

        CircuitBreaker kreis = circuitBreakerRegistry.circuitBreaker("product-service-cb");
        assertThat(kreis.getState()).isEqualTo(CircuitBreaker.State.OPEN);

        // Dritter Aufruf: Der Fallback antwortet sofort.
        warenkorbAufruf()
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.message").value(
                        org.hamcrest.Matchers.containsString("nicht erreichbar")));

        // Entscheidend: Der dritte Aufruf hat den product-service nicht mehr belastet.
        PRODUCT_SERVICE.verify(2, getRequestedFor(urlEqualTo("/products/1")));

        // Und der Warenkorb wurde durch den Ausfall nicht veraendert.
        assertThat(repository.findById("anna")).isEmpty();
    }

    @Test
    @DisplayName("Ein im Katalog unbekanntes Produkt oeffnet den Kreis nicht")
    void unbekanntesProduktOeffnetDenKreisNicht() throws Exception {
        PRODUCT_SERVICE.stubFor(get(urlEqualTo("/products/1"))
                .willReturn(aResponse().withStatus(404)));

        warenkorbAufruf().andExpect(status().isNotFound());
        warenkorbAufruf().andExpect(status().isNotFound());
        warenkorbAufruf().andExpect(status().isNotFound());

        CircuitBreaker kreis = circuitBreakerRegistry.circuitBreaker("product-service-cb");
        assertThat(kreis.getState()).isEqualTo(CircuitBreaker.State.CLOSED);

        // Alle drei Aufrufe sind wirklich beim Katalog angekommen.
        PRODUCT_SERVICE.verify(3, getRequestedFor(urlEqualTo("/products/1")));
    }

    private org.springframework.test.web.servlet.ResultActions warenkorbAufruf() throws Exception {
        return mockMvc.perform(post("/carts/{userId}/items", "anna")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"productId":1,"quantity":1}
                        """));
    }
}
