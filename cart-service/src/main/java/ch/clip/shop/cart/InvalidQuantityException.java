package ch.clip.shop.cart;

/** Wird geworfen, wenn eine Menge kleiner oder gleich 0 bestellt wird. */
public class InvalidQuantityException extends RuntimeException {

    public InvalidQuantityException(int menge) {
        super("Die Menge muss groesser als 0 sein, war aber " + menge + ".");
    }
}
