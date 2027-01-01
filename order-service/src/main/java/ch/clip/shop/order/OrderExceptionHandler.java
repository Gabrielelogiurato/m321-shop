package ch.clip.shop.order;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Übersetzt die fachlichen Ausnahmen in HTTP-Statuscodes. */
@RestControllerAdvice
public class OrderExceptionHandler {

    @ExceptionHandler(OrderNotFoundException.class)
    public ResponseEntity<ApiError> nichtGefunden(OrderNotFoundException fehler) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(ApiError.von(404, "Not Found", fehler.getMessage()));
    }

    /** 403, nicht 404: Die Bestellung existiert, sie gehört nur jemand anderem. */
    @ExceptionHandler(OrderAccessDeniedException.class)
    public ResponseEntity<ApiError> fremdeBestellung(OrderAccessDeniedException fehler) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(ApiError.von(403, "Forbidden", fehler.getMessage()));
    }

    @ExceptionHandler({EmptyCartException.class, InvalidStatusChangeException.class,
            UnbekannteIdentitaetException.class})
    public ResponseEntity<ApiError> ungueltig(RuntimeException fehler) {
        return ResponseEntity.badRequest()
                .body(ApiError.von(400, "Bad Request", fehler.getMessage()));
    }

    @ExceptionHandler(CartUnavailableException.class)
    public ResponseEntity<ApiError> warenkorbWeg(CartUnavailableException fehler) {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(ApiError.von(503, "Service Unavailable", fehler.getMessage()));
    }
}
