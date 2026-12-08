package ch.clip.shop.cart;

/** Wird geworfen, wenn der Produktkatalog die Produkt-Id nicht kennt. */
public class ProductNotFoundException extends RuntimeException {

    public ProductNotFoundException(Long productId) {
        super("Produkt mit der Id " + productId + " ist im Katalog nicht vorhanden.");
    }
}
