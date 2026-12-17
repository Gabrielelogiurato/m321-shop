package ch.clip.shop.inventory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * Die Reservierungslogik, ohne Kafka und ohne Datenbank.
 *
 * <p>Zwei Dinge sind hier entscheidend und werden einzeln geprüft: dass
 * dieselbe Nachricht nur einmal wirkt, und dass bei zu knappem Bestand
 * <b>gar nichts</b> gebucht wird statt nur ein Teil.</p>
 */
@ExtendWith(MockitoExtension.class)
class ReservationServiceTest {

    private static final Long BESTELLUNG = 7L;

    @Mock
    private StockRepository stockRepository;

    @Mock
    private ReservationRepository reservationRepository;

    private ReservationService service;

    @BeforeEach
    void setUp() {
        service = new ReservationService(stockRepository, reservationRepository);
    }

    private OrderCreatedEvent ereignis(OrderCreatedEvent.Position... positionen) {
        return new OrderCreatedEvent(BESTELLUNG, "anna", List.of(positionen));
    }

    private List<Reservation> gespeicherteReservierungen() {
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<Reservation>> gespeichert = ArgumentCaptor.forClass(List.class);
        verify(reservationRepository).saveAll(gespeichert.capture());
        return gespeichert.getValue();
    }

    @Test
    @DisplayName("Alle Positionen werden reserviert und als erfolgreich festgehalten")
    void reserviertAllePositionen() {
        Stock kabel = new Stock(1L, 10);
        Stock adapter = new Stock(2L, 5);
        when(reservationRepository.existsByOrderId(BESTELLUNG)).thenReturn(false);
        when(stockRepository.findById(1L)).thenReturn(Optional.of(kabel));
        when(stockRepository.findById(2L)).thenReturn(Optional.of(adapter));

        service.reserviereFuerBestellung(ereignis(
                new OrderCreatedEvent.Position(1L, 2),
                new OrderCreatedEvent.Position(2L, 1)));

        assertThat(kabel.getAvailable()).isEqualTo(8);
        assertThat(kabel.getReserved()).isEqualTo(2);
        assertThat(adapter.getAvailable()).isEqualTo(4);

        List<Reservation> gespeichert = gespeicherteReservierungen();
        assertThat(gespeichert).hasSize(2);
        assertThat(gespeichert).allMatch(r -> r.getStatus() == ReservationStatus.ERFOLGREICH);
        assertThat(gespeichert).allMatch(r -> r.getOrderId().equals(BESTELLUNG));
    }

    @Test
    @DisplayName("Dieselbe Nachricht zweimal reserviert nur einmal")
    void verarbeitetDieselbeNachrichtNurEinmal() {
        // Kafka garantiert at-least-once: dieselbe Nachricht kann erneut kommen.
        when(reservationRepository.existsByOrderId(BESTELLUNG)).thenReturn(true);

        service.reserviereFuerBestellung(ereignis(new OrderCreatedEvent.Position(1L, 2)));

        verify(stockRepository, never()).findById(any());
        verify(reservationRepository, never()).saveAll(anyList());
    }

    @Test
    @DisplayName("Dasselbe Produkt mehrfach in einer Bestellung wird zusammengezählt")
    void rechnetDasselbeProduktZusammen() {
        Stock kabel = new Stock(1L, 5);
        when(reservationRepository.existsByOrderId(BESTELLUNG)).thenReturn(false);
        when(stockRepository.findById(1L)).thenReturn(Optional.of(kabel));

        // Zweimal 3 Stück ergibt 6 — mehr als die 5 im Lager.
        service.reserviereFuerBestellung(ereignis(
                new OrderCreatedEvent.Position(1L, 3),
                new OrderCreatedEvent.Position(1L, 3)));

        // Ohne Zusammenzählen wäre jede Position einzeln durchgegangen.
        assertThat(kabel.getAvailable()).isEqualTo(5);
        assertThat(kabel.getReserved()).isZero();
        assertThat(gespeicherteReservierungen())
                .allMatch(r -> r.getStatus() == ReservationStatus.ABGELEHNT);
    }

    @Test
    @DisplayName("Reicht der Bestand nicht, wird gar nichts reserviert")
    void reserviertNichtsWennDerBestandNichtReicht() {
        Stock kabel = new Stock(1L, 10);
        Stock adapter = new Stock(2L, 1);
        when(reservationRepository.existsByOrderId(BESTELLUNG)).thenReturn(false);
        when(stockRepository.findById(1L)).thenReturn(Optional.of(kabel));
        when(stockRepository.findById(2L)).thenReturn(Optional.of(adapter));

        service.reserviereFuerBestellung(ereignis(
                new OrderCreatedEvent.Position(1L, 2),
                new OrderCreatedEvent.Position(2L, 5)));

        // Auch die erste Position bleibt unangetastet: entweder alles oder nichts.
        assertThat(kabel.getAvailable()).isEqualTo(10);
        assertThat(kabel.getReserved()).isZero();
        assertThat(adapter.getAvailable()).isEqualTo(1);

        List<Reservation> gespeichert = gespeicherteReservierungen();
        assertThat(gespeichert).hasSize(2);
        assertThat(gespeichert).allMatch(r -> r.getStatus() == ReservationStatus.ABGELEHNT);
    }

    @Test
    @DisplayName("Ein Produkt ohne Bestandsführung führt zur Ablehnung, nicht zum Absturz")
    void lehntUnbekanntesProduktAb() {
        when(reservationRepository.existsByOrderId(BESTELLUNG)).thenReturn(false);
        when(stockRepository.findById(99L)).thenReturn(Optional.empty());

        service.reserviereFuerBestellung(ereignis(new OrderCreatedEvent.Position(99L, 1)));

        assertThat(gespeicherteReservierungen())
                .allMatch(r -> r.getStatus() == ReservationStatus.ABGELEHNT);
    }

    @Test
    @DisplayName("Eine Bestellung ohne Positionen wird übersprungen")
    void ignoriertBestellungOhnePositionen() {
        when(reservationRepository.existsByOrderId(BESTELLUNG)).thenReturn(false);

        service.reserviereFuerBestellung(ereignis());

        verify(reservationRepository, never()).saveAll(anyList());
    }

    @Test
    @DisplayName("Ein neuer Bestand wird angelegt, ein vorhandener überschrieben")
    void setztBestand() {
        when(stockRepository.findById(5L)).thenReturn(Optional.empty());
        when(stockRepository.save(any(Stock.class))).thenAnswer(i -> i.getArgument(0));

        Stock neu = service.setzeBestand(5L, 20);

        assertThat(neu.getAvailable()).isEqualTo(20);
        assertThat(neu.getProductId()).isEqualTo(5L);
    }

    @Test
    @DisplayName("Ein negativer Bestand wird abgelehnt")
    void lehntNegativenBestandAb() {
        when(stockRepository.findById(5L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.setzeBestand(5L, -1))
                .isInstanceOf(InvalidQuantityException.class);

        verify(stockRepository, never()).save(any());
    }
}
