package ch.clip.shop.inventory;

/** Für dieses Produkt wird gar kein Bestand geführt. */
public class ProductNotInStockException extends RuntimeException {

    public ProductNotInStockException(Long productId) {
        super("Für Produkt " + productId + " wird kein Bestand geführt.");
    }
}
