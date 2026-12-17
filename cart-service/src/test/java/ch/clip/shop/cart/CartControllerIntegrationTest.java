package ch.clip.shop.cart;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.client.WireMock;
import com.github.tomakehurst.wiremock.core.WireMockConfiguration;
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
 * Controller, Service, Repository und eine <b>echte</b> MongoDB zusammen.
 *
 * <p>Der product-service wird von WireMock gespielt. So schlägt dieser Test
 * fehl, wenn <i>unser</i> Code kaputt ist, und nicht, wenn Gabrieles anderer
 * Service gerade nicht läuft.</p>
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CartControllerIntegrationTest {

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
        // Ohne Eureka braucht der Lastverteiler eine feste Adresse für den
        // Namen "product-service". Das macht der einfache Discovery-Client.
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
    private CartRepository repository;

    @BeforeEach
    void setUp() {
        repository.deleteAll();
        PRODUCT_SERVICE.resetAll();
        katalogAntwortet(1L, "Kabel", "12.90");
        katalogAntwortet(2L, "Adapter", "24.00");
    }

    private void katalogAntwortet(long id, String name, String preis) {
        PRODUCT_SERVICE.stubFor(WireMock.get(WireMock.urlEqualTo("/products/" + id))
                .willReturn(WireMock.aResponse().withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody("""
                                  {"id":%d,"name":"%s","description":"x","price":%s}
                                  """.formatted(id, name, preis))));
    }

    private String position(long productId, int menge) {
        return """
               {"productId":%d,"quantity":%d}
               """.formatted(productId, menge);
    }

    @Test
    @DisplayName("Zwei Produkte ergeben die richtige Summe und landen in der Datenbank")
    void legtZweiProdukteInDenWarenkorb() throws Exception {
        mockMvc.perform(post("/carts/anna/items").contentType(MediaType.APPLICATION_JSON)
                .content(position(1L, 2))).andExpect(status().isOk());

        mockMvc.perform(post("/carts/anna/items").contentType(MediaType.APPLICATION_JSON)
                        .content(position(2L, 1)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(2))
                .andExpect(jsonPath("$.total").value(49.80));

        assertThat(repository.findById("anna")).isPresent();
        assertThat(repository.findById("anna").orElseThrow().getItems()).hasSize(2);
    }

    @Test
    @DisplayName("Der gespeicherte Warenkorb wird beim Lesen vollständig zurückgegeben")
    void liestGespeichertenWarenkorb() throws Exception {
        mockMvc.perform(post("/carts/anna/items").contentType(MediaType.APPLICATION_JSON)
                .content(position(1L, 3))).andExpect(status().isOk());

        // Dieser Test deckt eine Falle ab: Wäre das Feld items in Cart final,
        // könnte Spring Data MongoDB es beim Laden nicht befüllen und der
        // Warenkorb käme leer zurück.
        mockMvc.perform(get("/carts/anna"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].quantity").value(3))
                .andExpect(jsonPath("$.total").value(38.70));
    }

    @Test
    @DisplayName("Ein leerer Warenkorb liefert 200 mit Summe 0.00")
    void liefertLeerenWarenkorb() throws Exception {
        mockMvc.perform(get("/carts/niemand"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(0))
                .andExpect(jsonPath("$.total").value(0.00));
    }

    @Test
    @DisplayName("Menge 0 liefert 400 und legt nichts an")
    void lehntMengeNullAb() throws Exception {
        mockMvc.perform(post("/carts/anna/items").contentType(MediaType.APPLICATION_JSON)
                        .content(position(1L, 0)))
                .andExpect(status().isBadRequest());

        assertThat(repository.findById("anna")).isEmpty();
    }

    @Test
    @DisplayName("Ein unbekanntes Produkt liefert 404")
    void liefert404FuerUnbekanntesProdukt() throws Exception {
        PRODUCT_SERVICE.stubFor(WireMock.get(WireMock.urlEqualTo("/products/99"))
                .willReturn(WireMock.aResponse().withStatus(404)));

        mockMvc.perform(post("/carts/anna/items").contentType(MediaType.APPLICATION_JSON)
                        .content(position(99L, 1)))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Eine entfernte Position ist danach weg, die Summe stimmt")
    void entferntPosition() throws Exception {
        mockMvc.perform(post("/carts/anna/items").contentType(MediaType.APPLICATION_JSON)
                .content(position(1L, 2))).andExpect(status().isOk());
        mockMvc.perform(post("/carts/anna/items").contentType(MediaType.APPLICATION_JSON)
                .content(position(2L, 1))).andExpect(status().isOk());

        mockMvc.perform(delete("/carts/anna/items/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.total").value(24.00));
    }

    @Test
    @DisplayName("Eine nicht vorhandene Position liefert 404")
    void liefert404FuerFremdePosition() throws Exception {
        mockMvc.perform(delete("/carts/anna/items/99"))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Der geleerte Warenkorb liefert 204 und ist danach leer")
    void leertWarenkorb() throws Exception {
        mockMvc.perform(post("/carts/anna/items").contentType(MediaType.APPLICATION_JSON)
                .content(position(1L, 2))).andExpect(status().isOk());

        mockMvc.perform(delete("/carts/anna")).andExpect(status().isNoContent());

        mockMvc.perform(get("/carts/anna"))
                .andExpect(jsonPath("$.items.length()").value(0))
                .andExpect(jsonPath("$.total").value(0.00));
    }
}
