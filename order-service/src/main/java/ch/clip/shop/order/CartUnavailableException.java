package ch.clip.shop.order;

/** Der Warenkorb ist nicht erreichbar. Es entsteht keine Bestellung. */
public class CartUnavailableException extends RuntimeException {

    public CartUnavailableException(Throwable ursache) {
        super("Der Warenkorb ist gerade nicht erreichbar. "
                + "Bitte später nochmals versuchen.", ursache);
    }
}
