package ch.clip.shop.product;

/** Wird geworfen, wenn eine Produkt-Id im Katalog nicht vorkommt. */
public class ProductNotFoundException extends RuntimeException {

    public ProductNotFoundException(Long id) {
        super("Produkt mit der Id " + id + " ist nicht vorhanden.");
    }
}
