package ch.clip.shop.order;

/** Wird geworfen, wenn jemand eine fremde Bestellung lesen will. */
public class OrderAccessDeniedException extends RuntimeException {

    public OrderAccessDeniedException(Long id) {
        super("Bestellung " + id + " gehört einer anderen Person.");
    }
}
