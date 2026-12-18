package ch.clip.shop.order;

import java.util.List;

/**
 * Das Ereignis, das nach dem Anlegen einer Bestellung an Kafka geht.
 *
 * <p>Es enthält nur, was das Lager zum Reservieren braucht: welche Produkte
 * in welcher Menge. Preise und Namen fehlen bewusst — das Lager hat damit
 * nichts zu tun, und ein schmales Ereignis koppelt die beiden Services
 * weniger stark aneinander.</p>
 */
public record OrderCreatedEvent(Long orderId, String userId, List<Position> items) {

    public record Position(Long productId, int quantity) {
    }

    public static OrderCreatedEvent von(Order bestellung) {
        return new OrderCreatedEvent(
                bestellung.getId(),
                bestellung.getUserId(),
                bestellung.getItems().stream()
                        .map(p -> new Position(p.getProductId(), p.getQuantity()))
                        .toList());
    }
}
