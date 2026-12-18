package ch.clip.shop.inventory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Die Buchungsregeln des Lagerbestands, ohne Spring und ohne Datenbank.
 *
 * <p>Kern der Sache: Eine Reservierung bucht nur um. Die Gesamtmenge im
 * Lager bleibt gleich, es verschiebt sich nur von «verfügbar» nach
 * «reserviert».</p>
 */
class StockTest {

    private Stock kabelMit(int verfuegbar) {
        return new Stock(1L, verfuegbar);
    }

    @Nested
    @DisplayName("Reservieren")
    class Reservieren {

        @Test
        @DisplayName("Eine Reservierung bucht von verfügbar nach reserviert um")
        void buchtUm() {
            Stock bestand = kabelMit(10);

            bestand.reserviere(3);

            assertThat(bestand.getAvailable()).isEqualTo(7);
            assertThat(bestand.getReserved()).isEqualTo(3);
        }

        @Test
        @DisplayName("Der Gesamtbestand bleibt bei einer Reservierung gleich")
        void gesamtbestandBleibtGleich() {
            Stock bestand = kabelMit(10);

            bestand.reserviere(4);

            assertThat(bestand.gesamt()).isEqualTo(10);
        }

        @Test
        @DisplayName("Der gesamte verfügbare Bestand darf reserviert werden")
        void erlaubtGenauDenGanzenBestand() {
            Stock bestand = kabelMit(5);

            bestand.reserviere(5);

            assertThat(bestand.getAvailable()).isZero();
            assertThat(bestand.getReserved()).isEqualTo(5);
        }

        @Test
        @DisplayName("Eine zu grosse Menge wird abgelehnt und ändert nichts")
        void lehntZuGrosseMengeAb() {
            Stock bestand = kabelMit(5);

            assertThatThrownBy(() -> bestand.reserviere(6))
                    .isInstanceOf(InsufficientStockException.class);

            assertThat(bestand.getAvailable()).isEqualTo(5);
            assertThat(bestand.getReserved()).isZero();
        }

        @Test
        @DisplayName("Aus einem leeren Lager lässt sich nichts reservieren")
        void lehntReservierungAusLeeremLagerAb() {
            Stock bestand = kabelMit(0);

            assertThatThrownBy(() -> bestand.reserviere(1))
                    .isInstanceOf(InsufficientStockException.class);
        }

        @Test
        @DisplayName("Menge 0 und negative Mengen werden abgelehnt")
        void lehntUngueltigeMengenAb() {
            Stock bestand = kabelMit(10);

            assertThatThrownBy(() -> bestand.reserviere(0))
                    .isInstanceOf(InvalidQuantityException.class);
            assertThatThrownBy(() -> bestand.reserviere(-2))
                    .isInstanceOf(InvalidQuantityException.class);

            assertThat(bestand.getAvailable()).isEqualTo(10);
        }

        @Test
        @DisplayName("kannReservieren sagt vorher, ob es reicht")
        void kannReservierenPrueftOhneZuBuchen() {
            Stock bestand = kabelMit(5);

            assertThat(bestand.kannReservieren(5)).isTrue();
            assertThat(bestand.kannReservieren(6)).isFalse();
            assertThat(bestand.kannReservieren(0)).isFalse();
            assertThat(bestand.kannReservieren(-1)).isFalse();

            // Geprüft, aber nichts gebucht.
            assertThat(bestand.getAvailable()).isEqualTo(5);
        }
    }

    @Nested
    @DisplayName("Freigeben")
    class Freigeben {

        @Test
        @DisplayName("Freigeben bucht zurück nach verfügbar")
        void buchtZurueck() {
            Stock bestand = kabelMit(10);
            bestand.reserviere(4);

            bestand.gibFrei(3);

            assertThat(bestand.getAvailable()).isEqualTo(9);
            assertThat(bestand.getReserved()).isEqualTo(1);
            assertThat(bestand.gesamt()).isEqualTo(10);
        }

        @Test
        @DisplayName("Mehr freigeben als reserviert ist wird abgelehnt")
        void lehntZuVielFreigebenAb() {
            Stock bestand = kabelMit(10);
            bestand.reserviere(2);

            assertThatThrownBy(() -> bestand.gibFrei(3))
                    .isInstanceOf(InsufficientStockException.class);

            assertThat(bestand.getReserved()).isEqualTo(2);
        }
    }

    @Nested
    @DisplayName("Bestand setzen")
    class BestandSetzen {

        @Test
        @DisplayName("Der verfügbare Bestand lässt sich neu setzen")
        void setztVerfuegbar() {
            Stock bestand = kabelMit(10);

            bestand.setzeVerfuegbar(42);

            assertThat(bestand.getAvailable()).isEqualTo(42);
        }

        @Test
        @DisplayName("Reservierte Mengen bleiben beim Setzen unberührt")
        void laesstReserviertesInRuhe() {
            Stock bestand = kabelMit(10);
            bestand.reserviere(3);

            bestand.setzeVerfuegbar(20);

            assertThat(bestand.getReserved()).isEqualTo(3);
            assertThat(bestand.gesamt()).isEqualTo(23);
        }

        @Test
        @DisplayName("Ein negativer Bestand wird abgelehnt")
        void lehntNegativenBestandAb() {
            Stock bestand = kabelMit(10);

            assertThatThrownBy(() -> bestand.setzeVerfuegbar(-1))
                    .isInstanceOf(InvalidQuantityException.class);

            assertThat(bestand.getAvailable()).isEqualTo(10);
        }
    }
}
