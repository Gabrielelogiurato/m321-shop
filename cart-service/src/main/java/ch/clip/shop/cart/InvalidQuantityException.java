package ch.clip.shop.cart;

/** Wird geworfen, wenn eine Menge null oder negativ ist. */
public class InvalidQuantityException extends RuntimeException {

    public InvalidQuantityException(int menge) {
        super("Die Menge muss mindestens 1 sein, war aber " + menge + ".");
    }
}
