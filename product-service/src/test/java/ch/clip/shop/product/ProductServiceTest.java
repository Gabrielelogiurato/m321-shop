package ch.clip.shop.product;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * Fachlogik des Katalogs, ohne Spring und ohne Datenbank.
 *
 * <p>Das Repository ist ein Mock. Geprueft wird nicht, ob es aufgerufen
 * wurde, sondern <b>was</b> dabei gespeichert wird und wann der Service
 * ablehnt.</p>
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

    private Product produkt(String name, String preis) {
        return new Product(name, "Beschreibung", new BigDecimal(preis));
    }

    @Nested
    @DisplayName("Anlegen")
    class Anlegen {

        @Test
        @DisplayName("Ein gueltiges Produkt wird mit getrimmtem Namen gespeichert")
        void legtProduktAn() {
            when(repository.findByNameIgnoreCase("Kabel")).thenReturn(Optional.empty());
            when(repository.save(any(Product.class))).thenAnswer(i -> i.getArgument(0));

            service.create(new ProductRequest("  Kabel  ", "USB-C", new BigDecimal("12.90")));

            ArgumentCaptor<Product> gespeichert = ArgumentCaptor.forClass(Product.class);
            verify(repository).save(gespeichert.capture());
            assertThat(gespeichert.getValue().getName()).isEqualTo("Kabel");
            assertThat(gespeichert.getValue().getPrice()).isEqualByComparingTo("12.90");
        }

        @Test
        @DisplayName("Der kleinstmoegliche Preis 0.01 ist erlaubt")
        void erlaubtKleinstmoeglichenPreis() {
            when(repository.findByNameIgnoreCase(any())).thenReturn(Optional.empty());
            when(repository.save(any(Product.class))).thenAnswer(i -> i.getArgument(0));

            ProductResponse antwort = service.create(
                    new ProductRequest("Guenstig", null, new BigDecimal("0.01")));

            assertThat(antwort.price()).isEqualByComparingTo("0.01");
        }

        @Test
        @DisplayName("Preis 0.00 wird abgelehnt und nichts gespeichert")
        void lehntPreisNullAb() {
            assertThatThrownBy(() -> service.create(
                    new ProductRequest("Gratis", null, new BigDecimal("0.00"))))
                    .isInstanceOf(InvalidProductException.class)
                    .hasMessageContaining("Preis");

            verify(repository, never()).save(any());
        }

        @Test
        @DisplayName("Ein negativer Preis wird abgelehnt")
        void lehntNegativenPreisAb() {
            assertThatThrownBy(() -> service.create(
                    new ProductRequest("Minus", null, new BigDecimal("-1.00"))))
                    .isInstanceOf(InvalidProductException.class);

            verify(repository, never()).save(any());
        }

        @Test
        @DisplayName("Ein fehlender Preis wird abgelehnt")
        void lehntFehlendenPreisAb() {
            assertThatThrownBy(() -> service.create(new ProductRequest("Ohne Preis", null, null)))
                    .isInstanceOf(InvalidProductException.class);

            verify(repository, never()).save(any());
        }

        @Test
        @DisplayName("Ein leerer Name wird abgelehnt")
        void lehntLeerenNamenAb() {
            assertThatThrownBy(() -> service.create(
                    new ProductRequest("   ", null, new BigDecimal("5.00"))))
                    .isInstanceOf(InvalidProductException.class)
                    .hasMessageContaining("Name");

            verify(repository, never()).save(any());
        }

        @Test
        @DisplayName("Ein bereits vergebener Name wird abgelehnt, auch mit anderer Schreibweise")
        void lehntDoppeltenNamenAb() {
            when(repository.findByNameIgnoreCase("kabel"))
                    .thenReturn(Optional.of(produkt("Kabel", "12.90")));

            assertThatThrownBy(() -> service.create(
                    new ProductRequest(" kabel ", null, new BigDecimal("9.90"))))
                    .isInstanceOf(InvalidProductException.class)
                    .hasMessageContaining("gibt es schon");

            verify(repository, never()).save(any());
        }
    }

    @Nested
    @DisplayName("Lesen")
    class Lesen {

        @Test
        @DisplayName("Alle Produkte kommen nach Namen sortiert")
        void liefertAlleSortiert() {
            when(repository.findAllByOrderByNameAsc())
                    .thenReturn(List.of(produkt("Adapter", "24.00"), produkt("Kabel", "12.90")));

            List<ProductResponse> alle = service.findAll();

            assertThat(alle).hasSize(2);
            assertThat(alle).extracting(ProductResponse::name)
                    .containsExactly("Adapter", "Kabel");
        }

        @Test
        @DisplayName("Eine unbekannte Id meldet ProductNotFoundException")
        void meldetUnbekannteId() {
            when(repository.findById(99L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.findById(99L))
                    .isInstanceOf(ProductNotFoundException.class)
                    .hasMessageContaining("99");
        }
    }

    @Nested
    @DisplayName("Aendern und loeschen")
    class AendernUndLoeschen {

        @Test
        @DisplayName("Ein Produkt darf seinen eigenen Namen behalten")
        void erlaubtGleichbleibendenNamen() {
            Product vorhanden = produkt("Kabel", "12.90");
            when(repository.findById(1L)).thenReturn(Optional.of(vorhanden));
            when(repository.findByNameIgnoreCase("Kabel")).thenReturn(Optional.of(vorhanden));
            when(repository.save(any(Product.class))).thenAnswer(i -> i.getArgument(0));

            ProductResponse antwort = service.update(1L,
                    new ProductRequest("Kabel", "neue Beschreibung", new BigDecimal("14.50")));

            assertThat(antwort.price()).isEqualByComparingTo("14.50");
            assertThat(antwort.description()).isEqualTo("neue Beschreibung");
        }

        @Test
        @DisplayName("Ein ungueltiger Preis beim Aendern wird abgelehnt")
        void lehntUngueltigenPreisBeimAendernAb() {
            assertThatThrownBy(() -> service.update(1L,
                    new ProductRequest("Kabel", null, new BigDecimal("-5.00"))))
                    .isInstanceOf(InvalidProductException.class);

            verify(repository, never()).save(any());
        }

        @Test
        @DisplayName("Eine unbekannte Id beim Loeschen meldet ProductNotFoundException")
        void meldetUnbekannteIdBeimLoeschen() {
            when(repository.existsById(99L)).thenReturn(false);

            assertThatThrownBy(() -> service.delete(99L))
                    .isInstanceOf(ProductNotFoundException.class);

            verify(repository, never()).deleteById(any());
        }

        @Test
        @DisplayName("Ein vorhandenes Produkt wird geloescht")
        void loeschtProdukt() {
            when(repository.existsById(1L)).thenReturn(true);

            service.delete(1L);

            verify(repository).deleteById(1L);
        }
    }
}
