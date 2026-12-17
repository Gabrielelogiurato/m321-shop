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
}
