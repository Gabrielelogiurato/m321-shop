package ch.clip.shop.cart;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Uebersetzt die fachlichen Ausnahmen in HTTP-Antworten. */
@RestControllerAdvice
public class CartExceptionHandler {

    @ExceptionHandler(InvalidQuantityException.class)
    public ResponseEntity<ApiError> handleUngueltigeMenge(InvalidQuantityException ausnahme) {
        return antwort(HttpStatus.BAD_REQUEST, ausnahme.getMessage());
    }

    @ExceptionHandler({ProductNotFoundException.class, CartItemNotFoundException.class})
    public ResponseEntity<ApiError> handleNichtGefunden(RuntimeException ausnahme) {
        return antwort(HttpStatus.NOT_FOUND, ausnahme.getMessage());
    }

    /**
     * Der Fallback des Circuit Breakers landet hier: Der Warenkorb bleibt
     * unveraendert und der Aufrufer bekommt eine klare Meldung statt eines
     * falschen Preises.
     */
    @ExceptionHandler(ProductCatalogUnavailableException.class)
    public ResponseEntity<ApiError> handleKatalogAusfall(ProductCatalogUnavailableException ausnahme) {
        return antwort(HttpStatus.SERVICE_UNAVAILABLE, ausnahme.getMessage());
    }

    private ResponseEntity<ApiError> antwort(HttpStatus status, String meldung) {
        return ResponseEntity.status(status).body(new ApiError(status.value(), meldung));
    }
}
