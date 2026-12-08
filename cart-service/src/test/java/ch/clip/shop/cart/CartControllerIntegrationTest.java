package ch.clip.shop.cart;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.options;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.github.tomakehurst.wiremock.WireMockServer;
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
 * Integrationstest des Warenkorbs: Controller, Service, Repository und eine
 * echte MongoDB im Container. Der product-service wird durch WireMock ersetzt,
 * damit der Test ohne den Nachbardienst laeuft.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Testcontainers
class CartControllerIntegrationTest {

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

    @BeforeEach
    void vorbereiten() {
        repository.deleteAll();
        PRODUCT_SERVICE.resetAll();
        PRODUCT_SERVICE.stubFor(get(urlEqualTo("/products/1")).willReturn(aResponse()
                .withHeader("Content-Type", "application/json")
                .withBody("""
                        {"id":1,"name":"USB-C Kabel","description":"1 Meter","price":12.90}
                        """)));
        PRODUCT_SERVICE.stubFor(get(urlEqualTo("/products/2")).willReturn(aResponse()
                .withHeader("Content-Type", "application/json")
                .withBody("""
                        {"id":2,"name":"HDMI Adapter","description":"USB-C auf HDMI","price":24.50}
                        """)));
        PRODUCT_SERVICE.stubFor(get(urlEqualTo("/products/99")).willReturn(aResponse().withStatus(404)));
    }

    @Test
    @DisplayName("Ein leerer Warenkorb wird mit Summe 0.00 geliefert")
    void liefertLeerenWarenkorb() throws Exception {
        mockMvc.perform(get("/carts/{userId}", "anna"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value("anna"))
                .andExpect(jsonPath("$.items.length()").value(0))
                .andExpect(jsonPath("$.total").value(0.00));
    }

    @Test
    @DisplayName("Zwei Produkte ergeben die richtige Summe und werden gespeichert")
    void legtZweiProdukteInDenWarenkorb() throws Exception {
        mockMvc.perform(post("/carts/{userId}/items", "anna")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"productId":1,"quantity":2}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(25.80));

        mockMvc.perform(post("/carts/{userId}/items", "anna")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"productId":2,"quantity":1}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(2))
                .andExpect(jsonPath("$.total").value(50.30));

        // Der Warenkorb liegt wirklich in MongoDB und wird neu geladen.
        Cart gespeichert = repository.findById("anna").orElseThrow();
        assertThat(gespeichert.getItems()).hasSize(2);
        assertThat(gespeichert.total()).isEqualByComparingTo("50.30");
    }

    @Test
    @DisplayName("Menge 0 liefert 400 und legt nichts an")
    void liefert400FuerMengeNull() throws Exception {
        mockMvc.perform(post("/carts/{userId}/items", "anna")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"productId":1,"quantity":0}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));

        assertThat(repository.findById("anna")).isEmpty();
    }

    @Test
    @DisplayName("Ein im Katalog unbekanntes Produkt liefert 404")
    void liefert404FuerUnbekanntesProdukt() throws Exception {
        mockMvc.perform(post("/carts/{userId}/items", "anna")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"productId":99,"quantity":1}
                                """))
                .andExpect(status().isNotFound());

        assertThat(repository.findById("anna")).isEmpty();
    }

    @Test
    @DisplayName("Eine entfernte Position verschwindet aus dem gespeicherten Warenkorb")
    void entferntPosition() throws Exception {
        mockMvc.perform(post("/carts/{userId}/items", "anna")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"productId":1,"quantity":2}
                        """)).andExpect(status().isOk());

        mockMvc.perform(delete("/carts/{userId}/items/{productId}", "anna", 1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(0))
                .andExpect(jsonPath("$.total").value(0.00));

        assertThat(repository.findById("anna").orElseThrow().isEmpty()).isTrue();
    }

    @Test
    @DisplayName("Das Entfernen einer nicht vorhandenen Position liefert 404")
    void liefert404FuerNichtVorhandenePosition() throws Exception {
        mockMvc.perform(delete("/carts/{userId}/items/{productId}", "anna", 1))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Leeren entfernt alle Positionen")
    void leertDenWarenkorb() throws Exception {
        mockMvc.perform(post("/carts/{userId}/items", "anna")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"productId":1,"quantity":2}
                        """)).andExpect(status().isOk());

        mockMvc.perform(delete("/carts/{userId}", "anna"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(0.00));

        assertThat(repository.findById("anna").orElseThrow().isEmpty()).isTrue();
    }
}
