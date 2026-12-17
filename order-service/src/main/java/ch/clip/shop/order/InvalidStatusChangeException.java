package ch.clip.shop.order;

/** Wird geworfen, wenn ein Statuswechsel fachlich nicht erlaubt ist. */
public class InvalidStatusChangeException extends RuntimeException {

    public InvalidStatusChangeException(OrderStatus von, OrderStatus nach) {
        super("Eine Bestellung im Status " + von + " kann nicht nach " + nach + " wechseln.");
    }
}
