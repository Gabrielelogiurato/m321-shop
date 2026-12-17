package ch.clip.shop.product;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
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
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Controller, Service, Repository und eine <b>echte</b> PostgreSQL zusammen.
 *
 * <p>Warum Testcontainers statt H2: Im Test soll dieselbe Datenbank laufen
 * wie im Betrieb. H2 verhaelt sich bei Datentypen — hier beim Dezimaltyp des
 * Preises — und bei Fehlermeldungen anders. Ein Test gegen H2 kann gruen sein
 * und die echte Abfrage trotzdem brechen.</p>
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Testcontainers
class ProductControllerIntegrationTest {

    static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>("postgres:16-alpine");

    static {
        POSTGRES.start();
    }

    @DynamicPropertySource
    static void datenbank(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper json;

    @Autowired
    private ProductRepository repository;

    @BeforeEach
    void leereDatenbank() {
        repository.deleteAll();
    }

    private String alsJson(String name, String preis) throws Exception {
        return json.writeValueAsString(
                new ProductRequest(name, "Beschreibung", new BigDecimal(preis)));
    }

    @Test
    @DisplayName("Ein angelegtes Produkt liefert 201 und steht danach in der Datenbank")
    void legtProduktAn() throws Exception {
        mockMvc.perform(post("/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(alsJson("Kabel", "12.90")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Kabel"))
                .andExpect(jsonPath("$.price").value(12.90));

        assertThat(repository.findByNameIgnoreCase("Kabel")).isPresent();
    }

    @Test
    @DisplayName("Der Preis kommt mit zwei Nachkommastellen zurueck, nicht als Fliesskomma")
    void behaeltDenGenauenPreis() throws Exception {
        mockMvc.perform(post("/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(alsJson("Genau", "0.10")))
                .andExpect(status().isCreated());

        BigDecimal gespeichert = repository.findByNameIgnoreCase("Genau").orElseThrow().getPrice();
        assertThat(gespeichert).isEqualByComparingTo("0.10");
        assertThat(gespeichert.scale()).isEqualTo(2);
    }

    @Test
    @DisplayName("Ein negativer Preis liefert 400 und legt nichts an")
    void lehntNegativenPreisAb() throws Exception {
        mockMvc.perform(post("/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(alsJson("Minus", "-1.00")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("Preis")));

        assertThat(repository.count()).isZero();
    }

    @Test
    @DisplayName("Ein doppelter Name liefert 400 und es bleibt bei einem Produkt")
    void lehntDoppeltenNamenAb() throws Exception {
        mockMvc.perform(post("/products").contentType(MediaType.APPLICATION_JSON)
                .content(alsJson("Kabel", "12.90"))).andExpect(status().isCreated());

        mockMvc.perform(post("/products").contentType(MediaType.APPLICATION_JSON)
                        .content(alsJson("kabel", "9.90")))
                .andExpect(status().isBadRequest());

        assertThat(repository.count()).isEqualTo(1);
    }

    @Test
    @DisplayName("Eine unbekannte Id liefert 404")
    void liefert404FuerUnbekannteId() throws Exception {
        mockMvc.perform(get("/products/9999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    @DisplayName("Die Liste kommt nach Namen sortiert")
    void liefertListeSortiert() throws Exception {
        mockMvc.perform(post("/products").contentType(MediaType.APPLICATION_JSON)
                .content(alsJson("Zange", "30.00"))).andExpect(status().isCreated());
        mockMvc.perform(post("/products").contentType(MediaType.APPLICATION_JSON)
                .content(alsJson("Adapter", "24.00"))).andExpect(status().isCreated());

        mockMvc.perform(get("/products"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].name").value("Adapter"))
                .andExpect(jsonPath("$[1].name").value("Zange"));
    }

    @Test
    @DisplayName("Ein Produkt laesst sich aendern und behaelt dabei seine Id")
    void aendertProdukt() throws Exception {
        String angelegt = mockMvc.perform(post("/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(alsJson("Kabel", "12.90")))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        Long id = json.readTree(angelegt).get("id").asLong();

        mockMvc.perform(put("/products/" + id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(alsJson("Kabel", "14.50")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.price").value(14.50));
    }

    @Test
    @DisplayName("Ein geloeschtes Produkt liefert 204 und ist danach weg")
    void loeschtProdukt() throws Exception {
        String angelegt = mockMvc.perform(post("/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(alsJson("Weg", "5.00")))
                .andReturn().getResponse().getContentAsString();
        Long id = json.readTree(angelegt).get("id").asLong();

        mockMvc.perform(delete("/products/" + id)).andExpect(status().isNoContent());
        mockMvc.perform(get("/products/" + id)).andExpect(status().isNotFound());
        assertThat(repository.count()).isZero();
    }
}
