package ch.clip.shop.order;

/** Wird geworfen, wenn zu einer Id keine Bestellung existiert. */
public class OrderNotFoundException extends RuntimeException {

    public OrderNotFoundException(Long id) {
        super("Bestellung " + id + " gibt es nicht.");
    }
}
