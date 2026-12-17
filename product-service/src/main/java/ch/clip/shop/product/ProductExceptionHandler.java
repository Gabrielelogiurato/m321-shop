package ch.clip.shop.product;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Uebersetzt die fachlichen Ausnahmen in HTTP-Statuscodes.
 *
 * <p>Ohne diese Stelle wuerde jede Ausnahme als 500 herauskommen. Ein
 * unbekanntes Produkt ist aber kein Serverfehler, sondern ein 404, und ein
 * negativer Preis ein 400.</p>
 */
@RestControllerAdvice
public class ProductExceptionHandler {

    @ExceptionHandler(ProductNotFoundException.class)
    public ResponseEntity<ApiError> nichtGefunden(ProductNotFoundException fehler) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(ApiError.von(404, "Not Found", fehler.getMessage()));
    }

    @ExceptionHandler(InvalidProductException.class)
    public ResponseEntity<ApiError> ungueltig(InvalidProductException fehler) {
        return ResponseEntity.badRequest()
                .body(ApiError.von(400, "Bad Request", fehler.getMessage()));
    }
}
