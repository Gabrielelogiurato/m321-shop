package ch.clip.shop.order;

import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Kapselt den Aufruf des cart-service und sichert ihn ab.
 *
 * <p>Die beiden Methoden haben <b>unterschiedliche</b> Fallbacks, und das ist
 * der entscheidende Punkt: Ein Fallback heisst nicht automatisch «mach
 * einfach weiter». Er ist die Antwort auf die Frage, was fachlich richtig
 * ist, wenn der Partner weg ist.</p>
 */
@Component
public class CartGateway {

    private static final Logger log = LoggerFactory.getLogger(CartGateway.class);

    private final CartClient client;

    public CartGateway(CartClient client) {
        this.client = client;
    }

    @CircuitBreaker(name = "cart-service-cb", fallbackMethod = "warenkorbNichtErreichbar")
    public CartResponse findByUserId(String userId) {
        return client.findByUserId(userId);
    }

    @CircuitBreaker(name = "cart-service-cb", fallbackMethod = "leerenNichtMoeglich")
    public void clear(String userId) {
        client.clear(userId);
    }

    /**
     * Beim Lesen bricht alles ab. Eine Bestellung ohne Positionen wäre
     * schlimmer als gar keine Bestellung.
     */
    @SuppressWarnings("unused")
    private CartResponse warenkorbNichtErreichbar(String userId, Throwable ursache) {
        log.warn("cart-service nicht erreichbar für {}: {}", userId, ursache.toString());
        throw new CartUnavailableException(ursache);
    }

    /**
     * Das Leeren passiert <b>nach</b> dem Speichern der Bestellung. Scheitert
     * es, darf die Bestellung trotzdem bestehen bleiben: Ein nicht geleerter
     * Warenkorb ist ärgerlich, eine verlorene Bestellung wäre schlimmer.
     */
    @SuppressWarnings("unused")
    private void leerenNichtMoeglich(String userId, Throwable ursache) {
        log.warn("Warenkorb von {} konnte nicht geleert werden: {}", userId, ursache.toString());
    }
}
