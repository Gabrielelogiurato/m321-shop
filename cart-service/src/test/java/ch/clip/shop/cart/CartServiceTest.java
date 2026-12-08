package ch.clip.shop.cart;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * Unit-Tests des Warenkorb-Service. Datenbank und Produktkatalog sind gemockt.
 */
@ExtendWith(MockitoExtension.class)
class CartServiceTest {

    private static final String BENUTZER = "anna";
    private static final ProductResponse KABEL =
            new ProductResponse(1L, "USB-C Kabel", "1 Meter", new BigDecimal("12.90"));

    @Mock
    private CartRepository repository;

    @Mock
    private ProductCatalog katalog;

    private CartService service;

    @BeforeEach
    void setUp() {
        service = new CartService(repository, katalog);
    }

    // --- Normalfall ---

    @Test
    @DisplayName("Ein Produkt wird mit Name und Preis aus dem Katalog hinzugefuegt")
    void fuegtProduktAusDemKatalogHinzu() {
        when(repository.findById(BENUTZER)).thenReturn(Optional.empty());
        when(katalog.findById(1L)).thenReturn(KABEL);
        when(repository.save(any(Cart.class))).thenAnswer(a -> a.getArgument(0));

        CartResponse antwort = service.addItem(BENUTZER, new AddItemRequest(1L, 2));

        assertThat(antwort.userId()).isEqualTo(BENUTZER);
        assertThat(antwort.items()).hasSize(1);
        assertThat(antwort.items().get(0).productName()).isEqualTo("USB-C Kabel");
        assertThat(antwort.items().get(0).subtotal()).isEqualByComparingTo("25.80");
        assertThat(antwort.total()).isEqualByComparingTo("25.80");

        ArgumentCaptor<Cart> gespeichert = ArgumentCaptor.forClass(Cart.class);
        verify(repository).save(gespeichert.capture());
        assertThat(gespeichert.getValue().getUserId()).isEqualTo(BENUTZER);
    }

    @Test
    @DisplayName("Ein unbekannter Benutzer bekommt einen leeren Warenkorb statt eines Fehlers")
    void liefertLeerenWarenkorbFuerUnbekanntenBenutzer() {
        when(repository.findById("neu")).thenReturn(Optional.empty());

        CartResponse antwort = service.getCart("neu");

        assertThat(antwort.items()).isEmpty();
        assertThat(antwort.total()).isEqualByComparingTo("0.00");
        verify(repository, never()).save(any());
    }

    @Test
    @DisplayName("Eine vorhandene Position wird entfernt und der Warenkorb gespeichert")
    void entferntPosition() {
        Cart warenkorb = new Cart(BENUTZER);
        warenkorb.addItem(1L, "USB-C Kabel", new BigDecimal("12.90"), 2);
        when(repository.findById(BENUTZER)).thenReturn(Optional.of(warenkorb));
        when(repository.save(any(Cart.class))).thenAnswer(a -> a.getArgument(0));

        CartResponse antwort = service.removeItem(BENUTZER, 1L);

        assertThat(antwort.items()).isEmpty();
        assertThat(antwort.total()).isEqualByComparingTo("0.00");
        verify(repository).save(any(Cart.class));
    }

    @Test
    @DisplayName("Leeren entfernt alle Positionen")
    void leertDenWarenkorb() {
        Cart warenkorb = new Cart(BENUTZER);
        warenkorb.addItem(1L, "USB-C Kabel", new BigDecimal("12.90"), 2);
        when(repository.findById(BENUTZER)).thenReturn(Optional.of(warenkorb));
        when(repository.save(any(Cart.class))).thenAnswer(a -> a.getArgument(0));

        CartResponse antwort = service.clear(BENUTZER);

        assertThat(antwort.items()).isEmpty();
    }

    // --- Grenz- und Fehlerfaelle ---

    @Test
    @DisplayName("Menge 0 wird abgelehnt, ohne den Produktkatalog zu belasten")
    void lehntMengeNullAbOhneKatalogaufruf() {
        assertThatThrownBy(() -> service.addItem(BENUTZER, new AddItemRequest(1L, 0)))
                .isInstanceOf(InvalidQuantityException.class);

        verify(katalog, never()).findById(anyLong());
        verify(repository, never()).save(any());
    }

    @Test
    @DisplayName("Negative Menge wird abgelehnt, ohne den Produktkatalog zu belasten")
    void lehntNegativeMengeAbOhneKatalogaufruf() {
        assertThatThrownBy(() -> service.addItem(BENUTZER, new AddItemRequest(1L, -3)))
                .isInstanceOf(InvalidQuantityException.class);

        verify(katalog, never()).findById(anyLong());
    }

    @Test
    @DisplayName("Ein im Katalog unbekanntes Produkt wird nicht in den Warenkorb gelegt")
    void lehntUnbekanntesProduktAb() {
        when(katalog.findById(99L)).thenThrow(new ProductNotFoundException(99L));

        assertThatThrownBy(() -> service.addItem(BENUTZER, new AddItemRequest(99L, 1)))
                .isInstanceOf(ProductNotFoundException.class);

        verify(repository, never()).save(any());
    }

    @Test
    @DisplayName("Faellt der Produktkatalog aus, wird der Warenkorb nicht veraendert")
    void aenderNichtsWennDerKatalogAusfaellt() {
        when(katalog.findById(1L))
                .thenThrow(new ProductCatalogUnavailableException(new RuntimeException("timeout")));

        assertThatThrownBy(() -> service.addItem(BENUTZER, new AddItemRequest(1L, 1)))
                .isInstanceOf(ProductCatalogUnavailableException.class);

        verify(repository, never()).save(any());
    }

    @Test
    @DisplayName("Das Entfernen einer nicht vorhandenen Position meldet einen Fehler")
    void meldetNichtVorhandenePosition() {
        Cart warenkorb = new Cart(BENUTZER);
        warenkorb.addItem(1L, "USB-C Kabel", new BigDecimal("12.90"), 1);
        when(repository.findById(BENUTZER)).thenReturn(Optional.of(warenkorb));

        assertThatThrownBy(() -> service.removeItem(BENUTZER, 99L))
                .isInstanceOf(CartItemNotFoundException.class);

        verify(repository, never()).save(any());
    }
}
