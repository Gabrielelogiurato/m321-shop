package ch.clip.shop.cart;

/** Wird geworfen, wenn eine Position entfernt werden soll, die nicht im Warenkorb liegt. */
public class CartItemNotFoundException extends RuntimeException {

    public CartItemNotFoundException(Long productId) {
        super("Produkt mit der Id " + productId + " liegt nicht im Warenkorb.");
    }
}
