package ch.clip.shop.cart;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Übersetzt die fachlichen Ausnahmen in HTTP-Statuscodes. */
@RestControllerAdvice
public class CartExceptionHandler {

    @ExceptionHandler(InvalidQuantityException.class)
    public ResponseEntity<ApiError> ungueltigeMenge(InvalidQuantityException fehler) {
        return ResponseEntity.badRequest()
                .body(ApiError.von(400, "Bad Request", fehler.getMessage()));
    }

    @ExceptionHandler({ProductNotFoundException.class, CartItemNotFoundException.class})
    public ResponseEntity<ApiError> nichtGefunden(RuntimeException fehler) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(ApiError.von(404, "Not Found", fehler.getMessage()));
    }

    /**
     * 503 statt 500: Der Fehler liegt nicht bei uns, und er ist
     * voraussichtlich vorübergehend. Der Aufrufer darf es später nochmals
     * versuchen.
     */
    @ExceptionHandler(ProductCatalogUnavailableException.class)
    public ResponseEntity<ApiError> katalogWeg(ProductCatalogUnavailableException fehler) {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(ApiError.von(503, "Service Unavailable", fehler.getMessage()));
    }
}
