package ch.clip.shop.cart;

/** Das Produkt gibt es im Katalog nicht. */
public class ProductNotFoundException extends RuntimeException {

    public ProductNotFoundException(Long productId) {
        super("Produkt " + productId + " gibt es im Katalog nicht.");
    }
}
