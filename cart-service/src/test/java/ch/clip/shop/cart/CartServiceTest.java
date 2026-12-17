package ch.clip.shop.cart;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * Das Zusammenspiel von Warenkorb, Katalog und Speicher — mit Mocks statt
 * echtem Katalog und echter Datenbank.
 *
 * <p>Geprüft wird vor allem, <b>was nicht passiert</b>, wenn etwas schiefgeht:
 * Bei ungültiger Menge darf der Katalog gar nicht erst gefragt werden, und
 * bei ausgefallenem Katalog darf nichts gespeichert werden.</p>
 */
@ExtendWith(MockitoExtension.class)
class CartServiceTest {

    @Mock
    private CartRepository repository;

    @Mock
    private ProductCatalog katalog;

    private CartService service;

    @BeforeEach
    void setUp() {
        service = new CartService(repository, katalog);
    }

    private ProductResponse kabel() {
        return new ProductResponse(1L, "Kabel", "USB-C", new BigDecimal("12.90"));
    }

    @Test
    @DisplayName("Ein Produkt aus dem Katalog landet mit Name und Preis im Warenkorb")
    void fuegtProduktAusDemKatalogHinzu() {
        when(katalog.findById(1L)).thenReturn(kabel());
        when(repository.findById("anna")).thenReturn(Optional.empty());
        when(repository.save(any(Cart.class))).thenAnswer(i -> i.getArgument(0));

        CartResponse antwort = service.addItem("anna", new AddItemRequest(1L, 2));

        assertThat(antwort.items()).hasSize(1);
        assertThat(antwort.items().get(0).productName()).isEqualTo("Kabel");
        assertThat(antwort.total()).isEqualByComparingTo("25.80");
    }

    @Test
    @DisplayName("Wer noch keinen Warenkorb hat, bekommt einen leeren statt eines Fehlers")
    void liefertLeerenWarenkorbFuerNeueBenutzerin() {
        when(repository.findById("neu")).thenReturn(Optional.empty());

        CartResponse antwort = service.findByUserId("neu");

        assertThat(antwort.items()).isEmpty();
        assertThat(antwort.total()).isEqualByComparingTo("0.00");
    }

    @Test
    @DisplayName("Menge 0 wird abgelehnt, ohne den Katalog zu fragen")
    void lehntMengeNullAbOhneKatalogaufruf() {
        assertThatThrownBy(() -> service.addItem("anna", new AddItemRequest(1L, 0)))
                .isInstanceOf(InvalidQuantityException.class);

        verify(katalog, never()).findById(any());
        verify(repository, never()).save(any());
    }

    @Test
    @DisplayName("Eine fehlende Menge wird wie 0 behandelt und abgelehnt")
    void lehntFehlendeMengeAb() {
        assertThatThrownBy(() -> service.addItem("anna", new AddItemRequest(1L, null)))
                .isInstanceOf(InvalidQuantityException.class);

        verify(katalog, never()).findById(any());
    }

    @Test
    @DisplayName("Ein unbekanntes Produkt wird abgelehnt und nichts gespeichert")
    void lehntUnbekanntesProduktAb() {
        when(katalog.findById(99L)).thenThrow(new ProductNotFoundException(99L));

        assertThatThrownBy(() -> service.addItem("anna", new AddItemRequest(99L, 1)))
                .isInstanceOf(ProductNotFoundException.class);

        verify(repository, never()).save(any());
    }

    @Test
    @DisplayName("Fällt der Katalog aus, bleibt der Warenkorb unverändert")
    void aendertNichtsWennDerKatalogAusfaellt() {
        when(katalog.findById(1L))
                .thenThrow(new ProductCatalogUnavailableException(new RuntimeException("weg")));

        assertThatThrownBy(() -> service.addItem("anna", new AddItemRequest(1L, 1)))
                .isInstanceOf(ProductCatalogUnavailableException.class);

        verify(repository, never()).save(any());
    }

    @Test
    @DisplayName("Eine nicht vorhandene Position meldet CartItemNotFoundException")
    void meldetNichtVorhandenePosition() {
        when(repository.findById("anna")).thenReturn(Optional.of(new Cart("anna")));

        assertThatThrownBy(() -> service.removeItem("anna", 99L))
                .isInstanceOf(CartItemNotFoundException.class);

        verify(repository, never()).save(any());
    }

    @Test
    @DisplayName("Nach dem Leeren wird der leere Warenkorb gespeichert")
    void leertUndSpeichert() {
        Cart warenkorb = new Cart("anna");
        warenkorb.fuegeHinzu(1L, "Kabel", new BigDecimal("12.90"), 2);
        when(repository.findById("anna")).thenReturn(Optional.of(warenkorb));
        when(repository.save(any(Cart.class))).thenAnswer(i -> i.getArgument(0));

        service.clear("anna");

        verify(repository).save(warenkorb);
        assertThat(warenkorb.istLeer()).isTrue();
    }
}
