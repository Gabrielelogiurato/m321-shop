package ch.clip.shop.inventory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.apache.kafka.common.serialization.StringSerializer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.serializer.JsonSerializer;
import org.springframework.kafka.test.EmbeddedKafkaBroker;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.kafka.test.utils.KafkaTestUtils;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;

/**
 * Prüft die Strecke über ein <b>echtes</b> Kafka: Nachricht senden, warten,
 * Bestand kontrollieren.
 *
 * <p>Gewartet wird mit Awaitility, nicht mit Thread.sleep. Ein festes Warten
 * ist entweder zu kurz — dann wird der Test unzuverlässig — oder zu lang,
 * dann bremst er jeden Durchlauf.</p>
 */
@SpringBootTest
@ActiveProfiles("test")
@EmbeddedKafka(partitions = 1, topics = OrderEventListener.TOPIC)
class OrderEventListenerIntegrationTest {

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
    private EmbeddedKafkaBroker broker;

    @Autowired
    private StockRepository stockRepository;

    @Autowired
    private ReservationRepository reservationRepository;

    @BeforeEach
    void setUp() {
        reservationRepository.deleteAll();
        stockRepository.deleteAll();
        stockRepository.save(new Stock(1L, 10));
        stockRepository.save(new Stock(2L, 2));
    }

    private void sende(OrderCreatedEvent ereignis) {
        Map<String, Object> einstellungen = KafkaTestUtils.producerProps(broker);
        KafkaTemplate<String, OrderCreatedEvent> absender = new KafkaTemplate<>(
                new DefaultKafkaProducerFactory<>(einstellungen,
                        new StringSerializer(), new JsonSerializer<>()));
        absender.send(OrderEventListener.TOPIC,
                String.valueOf(ereignis.orderId()), ereignis);
        absender.flush();
    }

    @Test
    @DisplayName("Eine Nachricht aus Kafka reserviert den Bestand")
    void reserviertNachNachricht() {
        sende(new OrderCreatedEvent(7L, "anna",
                List.of(new OrderCreatedEvent.Position(1L, 3))));

        await().atMost(Duration.ofSeconds(20)).untilAsserted(() -> {
            Stock bestand = stockRepository.findById(1L).orElseThrow();
            assertThat(bestand.getAvailable()).isEqualTo(7);
            assertThat(bestand.getReserved()).isEqualTo(3);
            assertThat(bestand.gesamt()).isEqualTo(10);
        });

        assertThat(reservationRepository.findByOrderId(7L))
                .allMatch(r -> r.getStatus() == ReservationStatus.ERFOLGREICH);
    }

    @Test
    @DisplayName("Reicht der Bestand nicht, wird nichts gebucht und ABGELEHNT festgehalten")
    void lehntAbWennDerBestandNichtReicht() {
        sende(new OrderCreatedEvent(8L, "anna",
                List.of(new OrderCreatedEvent.Position(2L, 5))));

        await().atMost(Duration.ofSeconds(20)).untilAsserted(() ->
                assertThat(reservationRepository.findByOrderId(8L)).isNotEmpty());

        assertThat(stockRepository.findById(2L).orElseThrow().getAvailable()).isEqualTo(2);
        assertThat(stockRepository.findById(2L).orElseThrow().getReserved()).isZero();
        assertThat(reservationRepository.findByOrderId(8L))
                .allMatch(r -> r.getStatus() == ReservationStatus.ABGELEHNT);
    }

    @Test
    @DisplayName("Dieselbe Nachricht zweimal reserviert nur einmal")
    void verarbeitetDieselbeNachrichtNurEinmal() {
        OrderCreatedEvent ereignis = new OrderCreatedEvent(9L, "anna",
                List.of(new OrderCreatedEvent.Position(1L, 4)));

        sende(ereignis);
        await().atMost(Duration.ofSeconds(20)).untilAsserted(() ->
                assertThat(stockRepository.findById(1L).orElseThrow().getReserved())
                        .isEqualTo(4));

        // Dieselbe Nachricht noch einmal: Kafka garantiert nur at-least-once.
        sende(ereignis);

        // Der Bestand darf sich nicht ein zweites Mal verändern.
        await().during(Duration.ofSeconds(3)).atMost(Duration.ofSeconds(10))
                .untilAsserted(() -> {
                    Stock bestand = stockRepository.findById(1L).orElseThrow();
                    assertThat(bestand.getReserved()).isEqualTo(4);
                    assertThat(bestand.getAvailable()).isEqualTo(6);
                });
    }
}
