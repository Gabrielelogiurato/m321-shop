package ch.clip.shop.inventory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;

/**
 * Controller, Service, Repository und eine echte PostgreSQL zusammen.
 *
 * <p>Seit Woche 15 verlangt der schreibende Endpunkt die Rolle ADMIN. Die
 * Rollen kommen in der Kopfzeile {@code X-User-Roles}, die das Gateway setzt.
 * Im Test wird sie direkt mitgeschickt — das Gateway ist hier nicht
 * beteiligt.</p>
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@EmbeddedKafka(partitions = 1, topics = OrderEventListener.TOPIC)
class InventoryControllerIntegrationTest {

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
    private StockRepository stockRepository;

    @Autowired
    private ReservationRepository reservationRepository;

    @BeforeEach
    void setUp() {
        reservationRepository.deleteAll();
        stockRepository.deleteAll();
        stockRepository.save(new Stock(1L, 50));
    }

    @Test
    @DisplayName("Ein vorhandener Bestand kommt mit verfügbar, reserviert und gesamt")
    void liefertBestand() throws Exception {
        mockMvc.perform(get("/inventory/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.productId").value(1))
                .andExpect(jsonPath("$.available").value(50))
                .andExpect(jsonPath("$.reserved").value(0))
                .andExpect(jsonPath("$.total").value(50));
    }

    @Test
    @DisplayName("Ein Produkt ohne Bestandsführung liefert 404")
    void liefert404FuerUnbekanntesProdukt() throws Exception {
        mockMvc.perform(get("/inventory/999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    @DisplayName("Alle Bestände kommen nach Produkt-Id sortiert")
    void liefertAlleSortiert() throws Exception {
        stockRepository.save(new Stock(3L, 10));
        stockRepository.save(new Stock(2L, 20));

        mockMvc.perform(get("/inventory"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].productId").value(1))
                .andExpect(jsonPath("$[1].productId").value(2))
                .andExpect(jsonPath("$[2].productId").value(3));
    }

    @Test
    @DisplayName("Als ADMIN lässt sich der Bestand setzen")
    void setztBestand() throws Exception {
        mockMvc.perform(put("/inventory/1").header(Rollen.KOPFZEILE, "CUSTOMER,ADMIN")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"available\":99}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(99));

        assertThat(stockRepository.findById(1L).orElseThrow().getAvailable()).isEqualTo(99);
    }

    @Test
    @DisplayName("Für ein neues Produkt wird ein Bestand angelegt")
    void legtNeuenBestandAn() throws Exception {
        mockMvc.perform(put("/inventory/7").header(Rollen.KOPFZEILE, "ADMIN")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"available\":12}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.productId").value(7));

        assertThat(stockRepository.findById(7L)).isPresent();
    }

    @Test
    @DisplayName("Ein negativer Bestand liefert 400 und ändert nichts")
    void lehntNegativenBestandAb() throws Exception {
        mockMvc.perform(put("/inventory/1").header(Rollen.KOPFZEILE, "ADMIN")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"available\":-5}"))
                .andExpect(status().isBadRequest());

        assertThat(stockRepository.findById(1L).orElseThrow().getAvailable()).isEqualTo(50);
    }

    // --- Geschuetzter Endpunkt ---

    @Test
    @DisplayName("Ohne die Rolle ADMIN liefert das Setzen 403 und ändert nichts")
    void ohneAdminKeinSchreiben() throws Exception {
        mockMvc.perform(put("/inventory/1").header(Rollen.KOPFZEILE, "CUSTOMER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"available\":1}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        assertThat(stockRepository.findById(1L).orElseThrow().getAvailable()).isEqualTo(50);
    }

    @Test
    @DisplayName("Ganz ohne Rollen-Kopfzeile liefert das Setzen 403")
    void ohneKopfzeileKeinSchreiben() throws Exception {
        mockMvc.perform(put("/inventory/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"available\":1}"))
                .andExpect(status().isForbidden());

        assertThat(stockRepository.findById(1L).orElseThrow().getAvailable()).isEqualTo(50);
    }

    @Test
    @DisplayName("Eine ähnlich aussehende Rolle genügt nicht")
    void aehnlicheRolleGenuegtNicht() throws Exception {
        mockMvc.perform(put("/inventory/1").header(Rollen.KOPFZEILE, "ADMINISTRATOR")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"available\":1}"))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Lesen bleibt für alle offen, auch ohne Rollen")
    void lesenBleibtOffen() throws Exception {
        mockMvc.perform(get("/inventory/1")).andExpect(status().isOk());
        mockMvc.perform(get("/inventory")).andExpect(status().isOk());
    }

    @Test
    @DisplayName("Eine vorhandene Reservierung kommt mit Status und Gesamtmenge")
    void liefertReservierung() throws Exception {
        reservationRepository.saveAll(List.of(
                new Reservation(7L, 1L, 2, ReservationStatus.ERFOLGREICH),
                new Reservation(7L, 2L, 3, ReservationStatus.ERFOLGREICH)));

        mockMvc.perform(get("/inventory/reservations/7"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.orderId").value(7))
                .andExpect(jsonPath("$.status").value("ERFOLGREICH"))
                .andExpect(jsonPath("$.items.length()").value(2))
                .andExpect(jsonPath("$.quantity").value(5));
    }

    @Test
    @DisplayName("Eine Bestellung ohne Reservierung liefert 404")
    void liefert404FuerUnbekannteBestellung() throws Exception {
        mockMvc.perform(get("/inventory/reservations/999"))
                .andExpect(status().isNotFound());
    }
}
