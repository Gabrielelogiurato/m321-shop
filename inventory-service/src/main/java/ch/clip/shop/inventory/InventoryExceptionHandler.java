package ch.clip.shop.inventory;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Übersetzt die fachlichen Ausnahmen in HTTP-Statuscodes. */
@RestControllerAdvice
public class InventoryExceptionHandler {

    @ExceptionHandler({ProductNotInStockException.class, ReservationNotFoundException.class})
    public ResponseEntity<ApiError> nichtGefunden(RuntimeException fehler) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(ApiError.von(404, "Not Found", fehler.getMessage()));
    }

    @ExceptionHandler({InvalidQuantityException.class, InsufficientStockException.class})
    public ResponseEntity<ApiError> ungueltig(RuntimeException fehler) {
        return ResponseEntity.badRequest()
                .body(ApiError.von(400, "Bad Request", fehler.getMessage()));
    }

    /**
     * 403, nicht 401: Wer hier ankommt, ist am Gateway bereits angemeldet —
     * ihm fehlt nur die Rolle.
     */
    @ExceptionHandler(NurFuerAdminException.class)
    public ResponseEntity<ApiError> nurFuerAdmin(NurFuerAdminException fehler) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(ApiError.von(403, "Forbidden", fehler.getMessage()));
    }
}
