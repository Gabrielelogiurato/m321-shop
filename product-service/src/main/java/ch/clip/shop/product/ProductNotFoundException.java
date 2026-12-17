package ch.clip.shop.product;

/** Wird geworfen, wenn zu einer Id kein Produkt existiert. */
public class ProductNotFoundException extends RuntimeException {

    public ProductNotFoundException(Long id) {
        super("Produkt " + id + " gibt es nicht.");
    }
}
