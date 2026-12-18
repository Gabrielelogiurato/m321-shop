package ch.clip.shop.inventory;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/**
 * Hört auf das Topic orders.created und löst die Reservierung aus.
 *
 * <p>Der Listener enthält bewusst <b>keine</b> Fachlogik. Er packt die
 * Nachricht aus und gibt sie weiter. Dadurch lässt sich die ganze
 * Reservierungslogik ohne Kafka testen, und dieser Test muss nur noch
 * prüfen, dass die Nachricht überhaupt ankommt.</p>
 */
@Component
public class OrderEventListener {

    public static final String TOPIC = "orders.created";

    private static final Logger log = LoggerFactory.getLogger(OrderEventListener.class);

    private final ReservationService service;

    public OrderEventListener(ReservationService service) {
        this.service = service;
    }

    @KafkaListener(topics = TOPIC, groupId = "inventory-service")
    public void onOrderCreated(OrderCreatedEvent ereignis) {
        log.info("Bestellung {} von {} erhalten", ereignis.orderId(), ereignis.userId());
        service.reserviereFuerBestellung(ereignis);
    }
}
