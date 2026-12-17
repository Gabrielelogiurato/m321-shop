package ch.clip.shop.order;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

/** Sendet die Bestellereignisse an Kafka. */
@Component
public class OrderEventPublisher {

    public static final String TOPIC = "orders.created";

    private static final Logger log = LoggerFactory.getLogger(OrderEventPublisher.class);

    private final KafkaTemplate<String, OrderCreatedEvent> kafkaTemplate;

    public OrderEventPublisher(KafkaTemplate<String, OrderCreatedEvent> kafkaTemplate) {
        this.kafkaTemplate = kafkaTemplate;
    }

    public void publishOrderCreated(OrderCreatedEvent ereignis) {
        // Die Bestell-Id ist der Schlüssel. Dadurch landen alle Nachrichten zu
        // einer Bestellung in derselben Partition und behalten ihre
        // Reihenfolge. Ohne Schlüssel verteilt Kafka sie frei.
        kafkaTemplate.send(TOPIC, String.valueOf(ereignis.orderId()), ereignis);
        log.info("Ereignis {} für Bestellung {} gesendet", TOPIC, ereignis.orderId());
    }
}
