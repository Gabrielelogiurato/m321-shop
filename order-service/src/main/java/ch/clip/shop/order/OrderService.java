package ch.clip.shop.order;

import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Fachlogik der Bestellung.
 *
 * <p>Die Reihenfolge beim Bestellen ist nicht beliebig, sondern bewusst
 * gewählt:</p>
 * <ol>
 *   <li><b>Warenkorb holen.</b> Fällt der cart-service aus, bricht alles hier
 *       ab und es entsteht keine halbe Bestellung.</li>
 *   <li><b>Bestellung speichern.</b> Erst danach hat sie eine Id.</li>
 *   <li><b>Ereignis senden.</b> Vorher ginge es gar nicht, weil die Id fehlt.
 *       Und fachlich wäre es falsch: Das Lager würde für eine Bestellung
 *       reservieren, die es noch gar nicht gibt.</li>
 *   <li><b>Warenkorb leeren.</b> Scheitert das, bleibt die Bestellung
 *       trotzdem bestehen.</li>
 * </ol>
 */
@Service
@Transactional
public class OrderService {

    private final OrderRepository repository;
    private final CartGateway warenkorb;
    private final OrderEventPublisher publisher;

    public OrderService(OrderRepository repository, CartGateway warenkorb,
                        OrderEventPublisher publisher) {
        this.repository = repository;
        this.warenkorb = warenkorb;
        this.publisher = publisher;
    }

    public OrderResponse create(String userId) {
        pruefeIdentitaet(userId);

        CartResponse inhalt = warenkorb.findByUserId(userId);
        if (inhalt.items() == null || inhalt.items().isEmpty()) {
            throw new EmptyCartException(userId);
        }

        List<OrderItem> positionen = inhalt.items().stream()
                .map(p -> new OrderItem(p.productId(), p.productName(),
                        p.unitPrice(), p.quantity()))
                .toList();

        Order bestellung = repository.save(new Order(userId, positionen, Instant.now()));

        publisher.publishOrderCreated(OrderCreatedEvent.von(bestellung));
        warenkorb.clear(userId);

        return OrderResponse.von(bestellung);
    }

    @Transactional(readOnly = true)
    public OrderResponse findById(Long id, String userId) {
        pruefeIdentitaet(userId);

        Order bestellung = ladeBestellung(id);
        if (!bestellung.gehoert(userId)) {
            throw new OrderAccessDeniedException(id);
        }
        return OrderResponse.von(bestellung);
    }

    @Transactional(readOnly = true)
    public List<OrderResponse> findByUserId(String userId) {
        pruefeIdentitaet(userId);

        return repository.findByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(OrderResponse::von)
                .toList();
    }

    public OrderResponse updateStatus(Long id, OrderStatus neuerStatus) {
        Order bestellung = ladeBestellung(id);
        bestellung.wechsleStatusZu(neuerStatus);
        return OrderResponse.von(repository.save(bestellung));
    }

    /**
     * Eine leere Kopfzeile ist keine Identität.
     *
     * <p>Ohne diese Prüfung würde ein leerer Wert als Benutzername
     * durchgereicht: Der Aufruf ginge mit leerem Namen an den cart-service,
     * liefe dort ins Leere und könnte sogar den Circuit Breaker öffnen. Ein
     * Fehler im Aufruf darf nicht den Partner-Service in Mitleidenschaft
     * ziehen.</p>
     */
    private void pruefeIdentitaet(String userId) {
        if (userId == null || userId.isBlank()) {
            throw new UnbekannteIdentitaetException();
        }
    }

    private Order ladeBestellung(Long id) {
        return repository.findById(id).orElseThrow(() -> new OrderNotFoundException(id));
    }
}
