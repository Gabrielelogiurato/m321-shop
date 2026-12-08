package ch.clip.shop.cart;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Unit-Tests der Warenkorb-Fachlogik. Keine Mocks und keine Infrastruktur:
 * geprueft wird nur, wie sich {@link Cart} verhaelt.
 */
class CartTest {

    private static final BigDecimal KABEL_PREIS = new BigDecimal("12.90");
    private static final BigDecimal ADAPTER_PREIS = new BigDecimal("24.50");

    @Nested
    @DisplayName("Summe")
    class Summe {

        @Test
        @DisplayName("Ein leerer Warenkorb hat die Summe 0.00")
        void leererWarenkorbHatSummeNull() {
            Cart warenkorb = new Cart("anna");

            assertThat(warenkorb.isEmpty()).isTrue();
            assertThat(warenkorb.total()).isEqualByComparingTo("0.00");
        }

        @Test
        @DisplayName("Die Summe einer Position ist Einzelpreis mal Menge")
        void summeEinerPosition() {
            Cart warenkorb = new Cart("anna");
            warenkorb.addItem(1L, "USB-C Kabel", KABEL_PREIS, 3);

            assertThat(warenkorb.total()).isEqualByComparingTo("38.70");
        }

        @Test
        @DisplayName("Die Summe mehrerer Positionen wird addiert")
        void summeMehrererPositionen() {
            Cart warenkorb = new Cart("anna");
            warenkorb.addItem(1L, "USB-C Kabel", KABEL_PREIS, 2);
            warenkorb.addItem(2L, "HDMI Adapter", ADAPTER_PREIS, 1);

            // 2 * 12.90 + 1 * 24.50
            assertThat(warenkorb.total()).isEqualByComparingTo("50.30");
        }

        @Test
        @DisplayName("Die Summe hat immer zwei Nachkommastellen")
        void summeHatZweiNachkommastellen() {
            Cart warenkorb = new Cart("anna");
            warenkorb.addItem(1L, "Rabattartikel", new BigDecimal("0.1"), 3);

            assertThat(warenkorb.total().scale()).isEqualTo(2);
            assertThat(warenkorb.total()).isEqualByComparingTo("0.30");
        }
    }

    @Nested
    @DisplayName("Positionen hinzufuegen")
    class Hinzufuegen {

        @Test
        @DisplayName("Dasselbe Produkt zweimal erhoeht die Menge statt eine zweite Position anzulegen")
        void gleichesProduktErhoehtDieMenge() {
            Cart warenkorb = new Cart("anna");
            warenkorb.addItem(1L, "USB-C Kabel", KABEL_PREIS, 2);
            warenkorb.addItem(1L, "USB-C Kabel", KABEL_PREIS, 3);

            assertThat(warenkorb.getItems()).hasSize(1);
            assertThat(warenkorb.getItems().get(0).getQuantity()).isEqualTo(5);
            assertThat(warenkorb.total()).isEqualByComparingTo("64.50");
        }

        @Test
        @DisplayName("Ein geaenderter Preis aus dem Katalog wird uebernommen")
        void uebernimmtNeuenPreis() {
            Cart warenkorb = new Cart("anna");
            warenkorb.addItem(1L, "USB-C Kabel", KABEL_PREIS, 1);
            warenkorb.addItem(1L, "USB-C Kabel (neu)", new BigDecimal("14.00"), 1);

            assertThat(warenkorb.getItems()).hasSize(1);
            assertThat(warenkorb.getItems().get(0).getUnitPrice()).isEqualByComparingTo("14.00");
            assertThat(warenkorb.getItems().get(0).getProductName()).isEqualTo("USB-C Kabel (neu)");
            assertThat(warenkorb.total()).isEqualByComparingTo("28.00");
        }

        @Test
        @DisplayName("Menge 0 wird abgelehnt")
        void lehntMengeNullAb() {
            Cart warenkorb = new Cart("anna");

            org.assertj.core.api.Assertions
                    .assertThatThrownBy(() -> warenkorb.addItem(1L, "USB-C Kabel", KABEL_PREIS, 0))
                    .isInstanceOf(InvalidQuantityException.class);

            assertThat(warenkorb.isEmpty()).isTrue();
        }

        @Test
        @DisplayName("Negative Menge wird abgelehnt")
        void lehntNegativeMengeAb() {
            Cart warenkorb = new Cart("anna");

            org.assertj.core.api.Assertions
                    .assertThatThrownBy(() -> warenkorb.addItem(1L, "USB-C Kabel", KABEL_PREIS, -2))
                    .isInstanceOf(InvalidQuantityException.class);

            assertThat(warenkorb.isEmpty()).isTrue();
        }

        @Test
        @DisplayName("Die Positionsliste nach aussen ist nicht veraenderbar")
        void positionslisteIstUnveraenderbar() {
            Cart warenkorb = new Cart("anna");
            warenkorb.addItem(1L, "USB-C Kabel", KABEL_PREIS, 1);

            org.assertj.core.api.Assertions
                    .assertThatThrownBy(() -> warenkorb.getItems().clear())
                    .isInstanceOf(UnsupportedOperationException.class);
        }
    }

    @Nested
    @DisplayName("Positionen entfernen")
    class Entfernen {

        @Test
        @DisplayName("Eine vorhandene Position wird entfernt und die Summe sinkt")
        void entferntVorhandenePosition() {
            Cart warenkorb = new Cart("anna");
            warenkorb.addItem(1L, "USB-C Kabel", KABEL_PREIS, 2);
            warenkorb.addItem(2L, "HDMI Adapter", ADAPTER_PREIS, 1);

            boolean entfernt = warenkorb.removeItem(1L);

            assertThat(entfernt).isTrue();
            assertThat(warenkorb.getItems()).hasSize(1);
            assertThat(warenkorb.total()).isEqualByComparingTo("24.50");
        }

        @Test
        @DisplayName("Eine nicht vorhandene Position meldet false und aendert nichts")
        void meldetNichtVorhandenePosition() {
            Cart warenkorb = new Cart("anna");
            warenkorb.addItem(1L, "USB-C Kabel", KABEL_PREIS, 2);

            boolean entfernt = warenkorb.removeItem(99L);

            assertThat(entfernt).isFalse();
            assertThat(warenkorb.getItems()).hasSize(1);
        }

        @Test
        @DisplayName("Leeren entfernt alle Positionen")
        void leertDenWarenkorb() {
            Cart warenkorb = new Cart("anna");
            warenkorb.addItem(1L, "USB-C Kabel", KABEL_PREIS, 2);
            warenkorb.addItem(2L, "HDMI Adapter", ADAPTER_PREIS, 1);

            warenkorb.clear();

            assertThat(warenkorb.isEmpty()).isTrue();
            assertThat(warenkorb.total()).isEqualByComparingTo("0.00");
        }
    }
}
