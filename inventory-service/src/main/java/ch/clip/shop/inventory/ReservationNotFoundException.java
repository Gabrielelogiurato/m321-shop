package ch.clip.shop.inventory;

/** Zu dieser Bestellung gibt es keine Reservierung. */
public class ReservationNotFoundException extends RuntimeException {

    public ReservationNotFoundException(Long orderId) {
        super("Zu Bestellung " + orderId + " gibt es keine Reservierung.");
    }
}
