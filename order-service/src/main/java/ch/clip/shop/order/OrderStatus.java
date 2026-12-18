package ch.clip.shop.order;

import java.util.Map;
import java.util.Set;

/**
 * Status einer Bestellung und die erlaubten Übergänge.
 *
 * <p>Die Regeln stehen bewusst hier und nicht im Service: So lässt sich
 * jeder einzelne Übergang prüfen, ohne Spring und ohne Datenbank.</p>
 *
 * <p>Eine leere Menge bedeutet Endstatus — von dort führt kein Weg mehr
 * heraus. Dadurch braucht es keine zweite Liste und die beiden Begriffe
 * können nicht auseinanderlaufen.</p>
 */
public enum OrderStatus {

    NEU,
    BEZAHLT,
    VERSANDT,
    GELIEFERT,
    STORNIERT;

    private static final Map<OrderStatus, Set<OrderStatus>> ERLAUBTE_WECHSEL = Map.of(
            NEU, Set.of(BEZAHLT, STORNIERT),
            BEZAHLT, Set.of(VERSANDT, STORNIERT),
            VERSANDT, Set.of(GELIEFERT),
            GELIEFERT, Set.of(),
            STORNIERT, Set.of());

    public boolean darfWechselnNach(OrderStatus neuerStatus) {
        return ERLAUBTE_WECHSEL.get(this).contains(neuerStatus);
    }

    public boolean istEndstatus() {
        return ERLAUBTE_WECHSEL.get(this).isEmpty();
    }
}
