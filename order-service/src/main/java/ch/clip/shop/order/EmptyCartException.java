package ch.clip.shop.order;

/** Aus einem leeren Warenkorb entsteht keine Bestellung. */
public class EmptyCartException extends RuntimeException {

    public EmptyCartException(String userId) {
        super("Der Warenkorb von " + userId + " ist leer.");
    }
}
