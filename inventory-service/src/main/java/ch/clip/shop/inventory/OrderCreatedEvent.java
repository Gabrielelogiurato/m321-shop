package ch.clip.shop.inventory;

import java.util.List;

/**
 * Das Ereignis, das der order-service auf orders.created sendet.
 *
 * <p>Bewusst eine eigene Kopie und keine gemeinsame Bibliothek: Sonst
 * müssten beide Services gleichzeitig aktualisiert werden, sobald sich
 * etwas ändert. Der Vertrag ist das Format der Nachricht, nicht eine
 * geteilte Klasse.</p>
 */
public record OrderCreatedEvent(Long orderId, String userId, List<Position> items) {

    public record Position(Long productId, int quantity) {
    }
}
