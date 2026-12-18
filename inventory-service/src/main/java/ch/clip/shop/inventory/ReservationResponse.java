package ch.clip.shop.inventory;

import java.util.List;

public record ReservationResponse(Long orderId, ReservationStatus status,
                                  List<ReservationItemResponse> items, int quantity) {

    public static ReservationResponse von(Long orderId, List<Reservation> reservierungen) {
        // Alle Zeilen einer Bestellung haben denselben Status, weil entweder
        // alles oder nichts reserviert wird.
        ReservationStatus status = reservierungen.get(0).getStatus();
        int gesamtmenge = reservierungen.stream().mapToInt(Reservation::getQuantity).sum();
        return new ReservationResponse(orderId, status,
                reservierungen.stream().map(ReservationItemResponse::von).toList(),
                gesamtmenge);
    }
}
