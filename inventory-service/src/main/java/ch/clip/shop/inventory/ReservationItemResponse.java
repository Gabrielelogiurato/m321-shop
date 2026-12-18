package ch.clip.shop.inventory;

public record ReservationItemResponse(Long productId, int quantity) {

    public static ReservationItemResponse von(Reservation reservierung) {
        return new ReservationItemResponse(reservierung.getProductId(),
                reservierung.getQuantity());
    }
}
