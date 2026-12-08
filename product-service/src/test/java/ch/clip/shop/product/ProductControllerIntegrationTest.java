package ch.clip.shop.product;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Integrationstest: Controller, Service, Repository und eine echte PostgreSQL-Datenbank
 * im Container arbeiten zusammen. Geprueft wird ueber HTTP, nicht ueber Mocks.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Testcontainers
class ProductControllerIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ProductRepository repository;

    @BeforeEach
    void leereDatenbank() {
        repository.deleteAll();
    }

    @Test
    @DisplayName("Ein angelegtes Produkt ist danach ueber die Liste und einzeln lesbar")
    void legtProduktAnUndLiestEsWiederAus() throws Exception {
        String antwort = mockMvc.perform(post("/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"USB-C Kabel","description":"1 Meter","price":12.90}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.name").value("USB-C Kabel"))
                .andReturn().getResponse().getContentAsString();

        assertThat(repository.count()).isEqualTo(1);

        Long id = repository.findByNameIgnoreCase("USB-C Kabel").orElseThrow().getId();
        assertThat(antwort).contains(String.valueOf(id));

        mockMvc.perform(get("/products/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.price").value(12.90));

        mockMvc.perform(get("/products"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    @DisplayName("Ein unbekanntes Produkt liefert 404 mit Meldung")
    void liefert404FuerUnbekanntesProdukt() throws Exception {
        mockMvc.perform(get("/products/{id}", 999_999))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value(
                        org.hamcrest.Matchers.containsString("999999")));
    }

    @Test
    @DisplayName("Ein Preis von 0 liefert 400 und es wird nichts gespeichert")
    void liefert400FuerPreisNull() throws Exception {
        mockMvc.perform(post("/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Gratisartikel","description":null,"price":0}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));

        assertThat(repository.count()).isZero();
    }

    @Test
    @DisplayName("Ein doppelter Name liefert 400")
    void liefert400FuerDoppeltenNamen() throws Exception {
        repository.save(new Product("Kabel", null, new BigDecimal("9.00")));

        mockMvc.perform(post("/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"kabel","description":null,"price":12.90}
                                """))
                .andExpect(status().isBadRequest());

        assertThat(repository.count()).isEqualTo(1);
    }

    @Test
    @DisplayName("Ein geloeschtes Produkt ist danach nicht mehr vorhanden")
    void loeschtProdukt() throws Exception {
        Long id = repository.save(new Product("Notizbuch", null, new BigDecimal("6.80"))).getId();

        mockMvc.perform(delete("/products/{id}", id))
                .andExpect(status().isNoContent());

        assertThat(repository.findById(id)).isEmpty();
        mockMvc.perform(get("/products/{id}", id)).andExpect(status().isNotFound());
    }
}
