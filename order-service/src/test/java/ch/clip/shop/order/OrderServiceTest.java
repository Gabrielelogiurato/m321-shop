package ch.clip.shop.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Instant;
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
 * Der Ablauf beim Bestellen, mit Mocks statt echtem Warenkorb und echtem Kafka.
 *
 * <p>Besonders wichtig sind die Fälle, in denen etwas schiefgeht: Dann darf
 * weder eine Bestellung noch ein Ereignis entstehen.</p>
 */
@ExtendWith(MockitoExtension.class)
class OrderServiceTest {

    @Mock
    private OrderRepository repository;

    @Mock
    private CartGateway warenkorb;

    @Mock
    private OrderEventPublisher publisher;

    private OrderService service;

    @BeforeEach
    void setUp() {
        service = new OrderService(repository, warenkorb, publisher);
    }

    private CartResponse gefuellterWarenkorb() {
        return new CartResponse("anna", List.of(
                new CartItemResponse(1L, "Kabel", new BigDecimal("12.90"), 2,
                        new BigDecimal("25.80")),
                new CartItemResponse(2L, "Adapter", new BigDecimal("24.00"), 1,
                        new BigDecimal("24.00"))), new BigDecimal("49.80"));
    }

    private Order bestellungVon(String userId) {
        return new Order(userId, List.of(
                new OrderItem(1L, "Kabel", new BigDecimal("12.90"), 2)), Instant.now());
    }

    @Test
    @DisplayName("Aus einem Warenkorb mit zwei Positionen entsteht eine Bestellung mit der richtigen Summe")
    void legtBestellungAusWarenkorbAn() {
        when(warenkorb.findByUserId("anna")).thenReturn(gefuellterWarenkorb());
        when(repository.save(any(Order.class))).thenAnswer(i -> i.getArgument(0));

        OrderResponse antwort = service.create("anna");

        assertThat(antwort.items()).hasSize(2);
        assertThat(antwort.total()).isEqualByComparingTo("49.80");
        assertThat(antwort.status()).isEqualTo(OrderStatus.NEU);
    }

    @Test
    @DisplayName("Name und Preis werden aus dem Warenkorb übernommen")
    void uebernimmtNamenUndPreis() {
        when(warenkorb.findByUserId("anna")).thenReturn(gefuellterWarenkorb());
        when(repository.save(any(Order.class))).thenAnswer(i -> i.getArgument(0));

        OrderResponse antwort = service.create("anna");

        assertThat(antwort.items().get(0).productName()).isEqualTo("Kabel");
        assertThat(antwort.items().get(0).unitPrice()).isEqualByComparingTo("12.90");
    }

    @Test
    @DisplayName("Nach der Bestellung wird der Warenkorb geleert")
    void leertDenWarenkorb() {
        when(warenkorb.findByUserId("anna")).thenReturn(gefuellterWarenkorb());
        when(repository.save(any(Order.class))).thenAnswer(i -> i.getArgument(0));

        service.create("anna");

        verify(warenkorb).clear("anna");
    }

    @Test
    @DisplayName("Es wird genau ein Ereignis mit allen Positionen gesendet")
    void sendetGenauEinEreignis() {
        when(warenkorb.findByUserId("anna")).thenReturn(gefuellterWarenkorb());
        when(repository.save(any(Order.class))).thenAnswer(i -> i.getArgument(0));

        service.create("anna");

        ArgumentCaptor<OrderCreatedEvent> gesendet =
                ArgumentCaptor.forClass(OrderCreatedEvent.class);
        verify(publisher).publishOrderCreated(gesendet.capture());
        assertThat(gesendet.getValue().items()).hasSize(2);
        assertThat(gesendet.getValue().items().get(0).quantity()).isEqualTo(2);
        assertThat(gesendet.getValue().userId()).isEqualTo("anna");
    }

    @Test
    @DisplayName("Ein leerer Warenkorb erzeugt weder Bestellung noch Ereignis")
    void lehntLeerenWarenkorbAb() {
        when(warenkorb.findByUserId("anna"))
                .thenReturn(new CartResponse("anna", List.of(), BigDecimal.ZERO));

        assertThatThrownBy(() -> service.create("anna"))
                .isInstanceOf(EmptyCartException.class);

        verify(repository, never()).save(any());
        verify(publisher, never()).publishOrderCreated(any());
    }

    @Test
    @DisplayName("Fällt der cart-service aus, entsteht keine Bestellung")
    void legtKeineBestellungAnWennDerWarenkorbAusfaellt() {
        when(warenkorb.findByUserId("anna"))
                .thenThrow(new CartUnavailableException(new RuntimeException("weg")));

        assertThatThrownBy(() -> service.create("anna"))
                .isInstanceOf(CartUnavailableException.class);

        verify(repository, never()).save(any());
        verify(publisher, never()).publishOrderCreated(any());
        verify(warenkorb, never()).clear(anyString());
    }

    @Test
    @DisplayName("Eine unbekannte Bestell-Id meldet OrderNotFoundException")
    void meldetUnbekannteBestellung() {
        when(repository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.findById(99L, "anna"))
                .isInstanceOf(OrderNotFoundException.class);
    }

    @Test
    @DisplayName("Eine fremde Bestellung darf nicht gelesen werden")
    void verweigertFremdeBestellung() {
        when(repository.findById(1L)).thenReturn(Optional.of(bestellungVon("anna")));

        assertThatThrownBy(() -> service.findById(1L, "bruno"))
                .isInstanceOf(OrderAccessDeniedException.class);
    }

    @Test
    @DisplayName("Die eigene Bestellung darf gelesen werden")
    void erlaubtEigeneBestellung() {
        when(repository.findById(1L)).thenReturn(Optional.of(bestellungVon("anna")));

        assertThat(service.findById(1L, "anna").userId()).isEqualTo("anna");
    }

    @Test
    @DisplayName("Ein erlaubter Statuswechsel wird gespeichert")
    void aendertStatus() {
        when(repository.findById(1L)).thenReturn(Optional.of(bestellungVon("anna")));
        when(repository.save(any(Order.class))).thenAnswer(i -> i.getArgument(0));

        assertThat(service.updateStatus(1L, OrderStatus.BEZAHLT).status())
                .isEqualTo(OrderStatus.BEZAHLT);
    }

    @Test
    @DisplayName("Ein unerlaubter Statuswechsel wird nicht gespeichert")
    void lehntUnerlaubtenStatuswechselAb() {
        when(repository.findById(1L)).thenReturn(Optional.of(bestellungVon("anna")));

        assertThatThrownBy(() -> service.updateStatus(1L, OrderStatus.GELIEFERT))
                .isInstanceOf(InvalidStatusChangeException.class);

        verify(repository, never()).save(any());
    }

    @Test
    @DisplayName("Eigene Bestellungen werden geliefert, neuste zuerst")
    void liefertEigeneBestellungen() {
        when(repository.findByUserIdOrderByCreatedAtDesc("anna"))
                .thenReturn(List.of(bestellungVon("anna"), bestellungVon("anna")));

        assertThat(service.findByUserId("anna")).hasSize(2);
    }
}
