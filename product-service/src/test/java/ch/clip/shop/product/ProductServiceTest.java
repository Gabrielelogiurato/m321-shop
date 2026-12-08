package ch.clip.shop.product;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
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
 * Unit-Tests der Fachlogik des Produktkatalogs. Das Repository ist gemockt,
 * geprueft wird ausschliesslich das Verhalten von {@link ProductService}.
 */
@ExtendWith(MockitoExtension.class)
class ProductServiceTest {

    @Mock
    private ProductRepository repository;

    private ProductService service;

    @BeforeEach
    void setUp() {
        service = new ProductService(repository);
    }

    // --- Normalfall ---

    @Test
    @DisplayName("Ein gueltiges Produkt wird gespeichert und mit Id zurueckgegeben")
    void legtGueltigesProduktAn() {
        when(repository.findByNameIgnoreCase("Kabel")).thenReturn(Optional.empty());
        when(repository.save(any(Product.class)))
                .thenAnswer(aufruf -> aufruf.getArgument(0));

        ProductResponse antwort = service.create(
                new ProductRequest("Kabel", "USB-C auf USB-C", new BigDecimal("12.90")));

        assertThat(antwort.name()).isEqualTo("Kabel");
        assertThat(antwort.price()).isEqualByComparingTo("12.90");

        ArgumentCaptor<Product> gespeichert = ArgumentCaptor.forClass(Product.class);
        verify(repository).save(gespeichert.capture());
        assertThat(gespeichert.getValue().getDescription()).isEqualTo("USB-C auf USB-C");
    }

    @Test
    @DisplayName("Leerzeichen um den Namen werden entfernt")
    void entferntLeerzeichenImNamen() {
        when(repository.findByNameIgnoreCase("Kabel")).thenReturn(Optional.empty());
        when(repository.save(any(Product.class))).thenAnswer(a -> a.getArgument(0));

        ProductResponse antwort = service.create(
                new ProductRequest("  Kabel  ", "Beschreibung", new BigDecimal("1.00")));

        assertThat(antwort.name()).isEqualTo("Kabel");
    }

    // --- Grenzfaelle ---

    @Test
    @DisplayName("Preis genau 0.01 ist der kleinste erlaubte Preis")
    void erlaubtKleinstmoeglichenPreis() {
        when(repository.findByNameIgnoreCase(anyString())).thenReturn(Optional.empty());
        when(repository.save(any(Product.class))).thenAnswer(a -> a.getArgument(0));

        ProductResponse antwort = service.create(
                new ProductRequest("Radiergummi", null, new BigDecimal("0.01")));

        assertThat(antwort.price()).isEqualByComparingTo("0.01");
    }

    @Test
    @DisplayName("Preis 0.00 wird abgelehnt")
    void lehntPreisNullAb() {
        assertThatThrownBy(() -> service.create(
                new ProductRequest("Gratisartikel", null, BigDecimal.ZERO)))
                .isInstanceOf(InvalidProductException.class)
                .hasMessageContaining("groesser als 0");

        verify(repository, never()).save(any());
    }

    // --- Fehlerfaelle ---

    @Test
    @DisplayName("Negativer Preis wird abgelehnt")
    void lehntNegativenPreisAb() {
        assertThatThrownBy(() -> service.create(
                new ProductRequest("Kabel", null, new BigDecimal("-1.00"))))
                .isInstanceOf(InvalidProductException.class);

        verify(repository, never()).save(any());
    }

    @Test
    @DisplayName("Fehlender Preis wird abgelehnt")
    void lehntFehlendenPreisAb() {
        assertThatThrownBy(() -> service.create(new ProductRequest("Kabel", null, null)))
                .isInstanceOf(InvalidProductException.class);
    }

    @Test
    @DisplayName("Leerer Name wird abgelehnt")
    void lehntLeerenNamenAb() {
        assertThatThrownBy(() -> service.create(
                new ProductRequest("   ", null, new BigDecimal("5.00"))))
                .isInstanceOf(InvalidProductException.class)
                .hasMessageContaining("Name");

        verify(repository, never()).save(any());
    }

    @Test
    @DisplayName("Ein bereits vorhandener Name wird abgelehnt")
    void lehntDoppeltenNamenAb() {
        // Die Suche ist case-insensitive, deshalb wird mit dem getrimmten Eingabenamen gesucht.
        when(repository.findByNameIgnoreCase("kabel"))
                .thenReturn(Optional.of(new Product("Kabel", null, new BigDecimal("9.00"))));

        assertThatThrownBy(() -> service.create(
                new ProductRequest("kabel", null, new BigDecimal("12.90"))))
                .isInstanceOf(InvalidProductException.class)
                .hasMessageContaining("vorhanden");

        verify(repository, never()).save(any());
    }

    @Test
    @DisplayName("Eine unbekannte Id liefert ProductNotFoundException")
    void meldetUnbekannteId() {
        when(repository.findById(42L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.findById(42L))
                .isInstanceOf(ProductNotFoundException.class)
                .hasMessageContaining("42");
    }

    @Test
    @DisplayName("Loeschen einer unbekannten Id liefert ProductNotFoundException")
    void meldetUnbekannteIdBeimLoeschen() {
        when(repository.existsById(42L)).thenReturn(false);

        assertThatThrownBy(() -> service.delete(42L))
                .isInstanceOf(ProductNotFoundException.class);

        verify(repository, never()).deleteById(any());
    }

    @Test
    @DisplayName("Aendern eines Produkts uebernimmt die neuen Werte")
    void aendertVorhandenesProdukt() {
        Product vorhanden = new Product("Kabel", "alt", new BigDecimal("12.90"));
        when(repository.findById(1L)).thenReturn(Optional.of(vorhanden));
        when(repository.save(any(Product.class))).thenAnswer(a -> a.getArgument(0));

        ProductResponse antwort = service.update(1L,
                new ProductRequest("Kabel", "neu", new BigDecimal("14.50")));

        assertThat(antwort.description()).isEqualTo("neu");
        assertThat(antwort.price()).isEqualByComparingTo("14.50");
    }

    @Test
    @DisplayName("Umbenennen auf einen schon vergebenen Namen wird abgelehnt")
    void lehntUmbenennenAufVergebenenNamenAb() {
        when(repository.findById(1L))
                .thenReturn(Optional.of(new Product("Kabel", "alt", new BigDecimal("12.90"))));
        when(repository.findByNameIgnoreCase("Adapter"))
                .thenReturn(Optional.of(new Product("Adapter", null, new BigDecimal("8.00"))));

        assertThatThrownBy(() -> service.update(1L,
                new ProductRequest("Adapter", "neu", new BigDecimal("14.50"))))
                .isInstanceOf(InvalidProductException.class)
                .hasMessageContaining("vorhanden");

        verify(repository, never()).save(any());
    }
}
