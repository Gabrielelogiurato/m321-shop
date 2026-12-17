package ch.clip.shop.cart;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Die Rechenregeln des Warenkorbs, ohne Spring und ohne Datenbank.
 *
 * <p>Das ist der Kern der Fachlogik: Wenn hier etwas falsch ist, stimmt am
 * Ende der Betrag auf der Bestellung nicht.</p>
 */
class CartTest {

    private static final BigDecimal KABEL_PREIS = new BigDecimal("12.90");
    private static final BigDecimal ADAPTER_PREIS = new BigDecimal("24.00");

    private Cart neuerWarenkorb() {
        return new Cart("anna");
    }

    @Nested
    @DisplayName("Hinzufuegen")
    class Hinzufuegen {

        @Test
        @DisplayName("Eine Position landet mit Name, Preis und Menge im Warenkorb")
        void fuegtPositionHinzu() {
            Cart warenkorb = neuerWarenkorb();

            warenkorb.fuegeHinzu(1L, "Kabel", KABEL_PREIS, 2);

            assertThat(warenkorb.getItems()).hasSize(1);
            CartItem position = warenkorb.getItems().get(0);
            assertThat(position.getProductId()).isEqualTo(1L);
            assertThat(position.getProductName()).isEqualTo("Kabel");
            assertThat(position.getUnitPrice()).isEqualByComparingTo("12.90");
            assertThat(position.getQuantity()).isEqualTo(2);
        }

        @Test
        @DisplayName("Dasselbe Produkt zweimal erhoeht die Menge statt eine zweite Position anzulegen")
        void gleichesProduktErhoehtDieMenge() {
            Cart warenkorb = neuerWarenkorb();

            warenkorb.fuegeHinzu(1L, "Kabel", KABEL_PREIS, 2);
            warenkorb.fuegeHinzu(1L, "Kabel", KABEL_PREIS, 3);

            assertThat(warenkorb.getItems()).hasSize(1);
            assertThat(warenkorb.getItems().get(0).getQuantity()).isEqualTo(5);
        }

        @Test
        @DisplayName("Ein geaenderter Katalogpreis wird beim erneuten Hinzufuegen uebernommen")
        void uebernimmtNeuenPreis() {
            Cart warenkorb = neuerWarenkorb();

            warenkorb.fuegeHinzu(1L, "Kabel", KABEL_PREIS, 1);
            warenkorb.fuegeHinzu(1L, "Kabel neu", new BigDecimal("13.90"), 1);

            CartItem position = warenkorb.getItems().get(0);
            assertThat(position.getProductName()).isEqualTo("Kabel neu");
            assertThat(position.getUnitPrice()).isEqualByComparingTo("13.90");
            assertThat(position.getQuantity()).isEqualTo(2);
        }

        @Test
        @DisplayName("Menge 0 wird abgelehnt und der Warenkorb bleibt unveraendert")
        void lehntMengeNullAb() {
            Cart warenkorb = neuerWarenkorb();

            assertThatThrownBy(() -> warenkorb.fuegeHinzu(1L, "Kabel", KABEL_PREIS, 0))
                    .isInstanceOf(InvalidQuantityException.class);

            assertThat(warenkorb.getItems()).isEmpty();
        }

        @Test
        @DisplayName("Eine negative Menge wird abgelehnt")
        void lehntNegativeMengeAb() {
            Cart warenkorb = neuerWarenkorb();

            assertThatThrownBy(() -> warenkorb.fuegeHinzu(1L, "Kabel", KABEL_PREIS, -3))
                    .isInstanceOf(InvalidQuantityException.class);

            assertThat(warenkorb.getItems()).isEmpty();
        }
    }

    @Nested
    @DisplayName("Entfernen und leeren")
    class EntfernenUndLeeren {

        @Test
        @DisplayName("Eine vorhandene Position wird vollstaendig entfernt")
        void entferntPosition() {
            Cart warenkorb = neuerWarenkorb();
            warenkorb.fuegeHinzu(1L, "Kabel", KABEL_PREIS, 2);
            warenkorb.fuegeHinzu(2L, "Adapter", ADAPTER_PREIS, 1);

            warenkorb.entferne(1L);

            assertThat(warenkorb.getItems()).hasSize(1);
            assertThat(warenkorb.getItems().get(0).getProductId()).isEqualTo(2L);
        }

        @Test
        @DisplayName("Eine nicht vorhandene Position meldet CartItemNotFoundException")
        void meldetNichtVorhandenePosition() {
            Cart warenkorb = neuerWarenkorb();
            warenkorb.fuegeHinzu(1L, "Kabel", KABEL_PREIS, 1);

            assertThatThrownBy(() -> warenkorb.entferne(99L))
                    .isInstanceOf(CartItemNotFoundException.class)
                    .hasMessageContaining("99");

            assertThat(warenkorb.getItems()).hasSize(1);
        }

        @Test
        @DisplayName("Nach dem Leeren ist der Warenkorb leer und die Summe 0.00")
        void leertDenWarenkorb() {
            Cart warenkorb = neuerWarenkorb();
            warenkorb.fuegeHinzu(1L, "Kabel", KABEL_PREIS, 2);

            warenkorb.leere();

            assertThat(warenkorb.istLeer()).isTrue();
            assertThat(warenkorb.summe()).isEqualByComparingTo("0.00");
        }
    }

    @Nested
    @DisplayName("Summe")
    class Summe {

        @Test
        @DisplayName("Ein leerer Warenkorb hat die Summe 0.00")
        void leererWarenkorbHatSummeNull() {
            assertThat(neuerWarenkorb().summe()).isEqualByComparingTo("0.00");
        }

        @Test
        @DisplayName("Die Summe einer Position ist Preis mal Menge")
        void summeEinerPosition() {
            Cart warenkorb = neuerWarenkorb();
            warenkorb.fuegeHinzu(1L, "Kabel", KABEL_PREIS, 2);

            assertThat(warenkorb.summe()).isEqualByComparingTo("25.80");
        }

        @Test
        @DisplayName("Die Summe mehrerer Positionen wird addiert")
        void summeMehrererPositionen() {
            Cart warenkorb = neuerWarenkorb();
            warenkorb.fuegeHinzu(1L, "Kabel", KABEL_PREIS, 2);
            warenkorb.fuegeHinzu(2L, "Adapter", ADAPTER_PREIS, 1);

            assertThat(warenkorb.summe()).isEqualByComparingTo("49.80");
        }

        @Test
        @DisplayName("Die Summe hat immer genau zwei Nachkommastellen")
        void summeHatZweiNachkommastellen() {
            Cart warenkorb = neuerWarenkorb();
            warenkorb.fuegeHinzu(1L, "Drittel", new BigDecimal("0.333"), 3);

            assertThat(warenkorb.summe().scale()).isEqualTo(2);
            assertThat(warenkorb.summe()).isEqualByComparingTo("1.00");
        }
    }
}
