package ch.clip.shop.order;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.EnumSet;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Die erlaubten Statuswechsel einer Bestellung.
 *
 * <p>Die Regeln stehen im Enum und nicht im Service. Dadurch lässt sich
 * jeder einzelne Übergang prüfen, ohne Spring und ohne Datenbank.</p>
 */
class OrderStatusTest {

    @ParameterizedTest(name = "{0} darf nach {1}")
    @CsvSource({
            "NEU, BEZAHLT",
            "NEU, STORNIERT",
            "BEZAHLT, VERSANDT",
            "BEZAHLT, STORNIERT",
            "VERSANDT, GELIEFERT"
    })
    @DisplayName("Erlaubte Übergänge")
    void erlaubteUebergaenge(OrderStatus von, OrderStatus nach) {
        assertThat(von.darfWechselnNach(nach)).isTrue();
    }

    @ParameterizedTest(name = "{0} darf nicht nach {1}")
    @CsvSource({
            "NEU, VERSANDT",
            "NEU, GELIEFERT",
            "NEU, NEU",
            "BEZAHLT, GELIEFERT",
            "BEZAHLT, NEU",
            "VERSANDT, STORNIERT",
            "VERSANDT, BEZAHLT",
            "GELIEFERT, STORNIERT",
            "GELIEFERT, VERSANDT",
            "STORNIERT, NEU",
            "STORNIERT, BEZAHLT"
    })
    @DisplayName("Verbotene Übergänge")
    void verboteneUebergaenge(OrderStatus von, OrderStatus nach) {
        assertThat(von.darfWechselnNach(nach)).isFalse();
    }

    @Test
    @DisplayName("GELIEFERT und STORNIERT sind Endstatus, die übrigen nicht")
    void endstatus() {
        Set<OrderStatus> enden = EnumSet.of(OrderStatus.GELIEFERT, OrderStatus.STORNIERT);

        for (OrderStatus status : OrderStatus.values()) {
            assertThat(status.istEndstatus())
                    .as("istEndstatus von %s", status)
                    .isEqualTo(enden.contains(status));
        }
    }

    @Test
    @DisplayName("Aus einem Endstatus führt kein Weg mehr heraus")
    void ausEinemEndstatusGehtNichtsMehr() {
        for (OrderStatus ende : EnumSet.of(OrderStatus.GELIEFERT, OrderStatus.STORNIERT)) {
            for (OrderStatus ziel : OrderStatus.values()) {
                assertThat(ende.darfWechselnNach(ziel))
                        .as("%s -> %s", ende, ziel)
                        .isFalse();
            }
        }
    }
}
