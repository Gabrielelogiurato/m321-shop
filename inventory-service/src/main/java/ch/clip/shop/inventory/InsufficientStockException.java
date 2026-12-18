package ch.clip.shop.inventory;

/** Wird geworfen, wenn der Bestand für eine Buchung nicht reicht. */
public class InsufficientStockException extends RuntimeException {

    public InsufficientStockException(Long productId, int vorhanden, int verlangt) {
        super("Produkt " + productId + ": verlangt " + verlangt
                + ", vorhanden aber nur " + vorhanden + ".");
    }
}
