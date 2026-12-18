package ch.clip.shop.inventory;

/** Wird geworfen, wenn eine Menge null oder negativ ist. */
public class InvalidQuantityException extends RuntimeException {

    public InvalidQuantityException(int menge) {
        super("Die Menge muss positiv sein, war aber " + menge + ".");
    }
}
