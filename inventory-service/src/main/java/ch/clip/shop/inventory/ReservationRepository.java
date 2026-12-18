package ch.clip.shop.inventory;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReservationRepository extends JpaRepository<Reservation, Long> {

    List<Reservation> findByOrderId(Long orderId);

    /** Für die Prüfung, ob eine Bestellung schon verarbeitet wurde. */
    boolean existsByOrderId(Long orderId);
}
