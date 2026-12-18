package ch.clip.shop.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Summe, Besitzverhältnis und Statuswechsel einer Bestellung — ohne Spring
 * und ohne Datenbank.
 */
class OrderTest {

    private static final Instant JETZT = Instant.parse("2026-12-17T10:00:00Z");

    private OrderItem position(long id, String name, String preis, int menge) {
        return new OrderItem(id, name, new BigDecimal(preis), menge);
    }

    private Order bestellungVonAnna() {
        return new Order("anna", List.of(
                position(1L, "Kabel", "12.90", 2),
                position(2L, "Adapter", "24.00", 1)), JETZT);
    }

    @Test
    @DisplayName("Eine neue Bestellung hat den Status NEU")
    void neueBestellungIstNeu() {
        assertThat(bestellungVonAnna().getStatus()).isEqualTo(OrderStatus.NEU);
    }

    @Test
    @DisplayName("Die Summe ist die Summe aller Positionen")
    void summeAllerPositionen() {
        assertThat(bestellungVonAnna().summe()).isEqualByComparingTo("49.80");
    }

    @Test
    @DisplayName("Die Summe hat zwei Nachkommastellen")
    void summeHatZweiNachkommastellen() {
        Order bestellung = new Order("anna",
                List.of(position(1L, "Drittel", "0.333", 3)), JETZT);

        assertThat(bestellung.summe().scale()).isEqualTo(2);
        assertThat(bestellung.summe()).isEqualByComparingTo("1.00");
    }

    @Test
    @DisplayName("Eine Bestellung ohne Positionen hat die Summe 0.00")
    void leereBestellungHatSummeNull() {
        assertThat(new Order("anna", List.of(), JETZT).summe()).isEqualByComparingTo("0.00");
    }

    @Test
    @DisplayName("Die Bestellung gehört der Person, die sie aufgegeben hat")
    void gehoertDerEigenenPerson() {
        assertThat(bestellungVonAnna().gehoert("anna")).isTrue();
    }

    @Test
    @DisplayName("Einer anderen Person gehört sie nicht")
    void gehoertFremderPersonNicht() {
        assertThat(bestellungVonAnna().gehoert("bruno")).isFalse();
    }

    @Test
    @DisplayName("Ein erlaubter Statuswechsel wird übernommen")
    void erlaubterStatuswechsel() {
        Order bestellung = bestellungVonAnna();

        bestellung.wechsleStatusZu(OrderStatus.BEZAHLT);

        assertThat(bestellung.getStatus()).isEqualTo(OrderStatus.BEZAHLT);
    }

    @Test
    @DisplayName("Ein verbotener Statuswechsel wird abgelehnt und ändert nichts")
    void verbotenerStatuswechsel() {
        Order bestellung = bestellungVonAnna();

        assertThatThrownBy(() -> bestellung.wechsleStatusZu(OrderStatus.GELIEFERT))
                .isInstanceOf(InvalidStatusChangeException.class)
                .hasMessageContaining("NEU")
                .hasMessageContaining("GELIEFERT");

        assertThat(bestellung.getStatus()).isEqualTo(OrderStatus.NEU);
    }

    @Test
    @DisplayName("Eine gelieferte Bestellung kann nicht mehr storniert werden")
    void lehntStornoNachLieferungAb() {
        Order bestellung = bestellungVonAnna();
        bestellung.wechsleStatusZu(OrderStatus.BEZAHLT);
        bestellung.wechsleStatusZu(OrderStatus.VERSANDT);
        bestellung.wechsleStatusZu(OrderStatus.GELIEFERT);

        assertThatThrownBy(() -> bestellung.wechsleStatusZu(OrderStatus.STORNIERT))
                .isInstanceOf(InvalidStatusChangeException.class);

        assertThat(bestellung.getStatus()).isEqualTo(OrderStatus.GELIEFERT);
    }

    @Test
    @DisplayName("Die Positionen lassen sich von aussen nicht verändern")
    void positionenSindVonAussenUnveraenderlich() {
        Order bestellung = bestellungVonAnna();

        assertThatThrownBy(() -> bestellung.getItems().clear())
                .isInstanceOf(UnsupportedOperationException.class);

        assertThat(bestellung.getItems()).hasSize(2);
    }
}
