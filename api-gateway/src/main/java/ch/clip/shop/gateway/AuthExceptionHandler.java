package ch.clip.shop.gateway;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Macht aus einer fehlgeschlagenen Anmeldung eine saubere 401-Antwort. */
@RestControllerAdvice(assignableTypes = AuthController.class)
public class AuthExceptionHandler {

    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ApiError> handleAnmeldungFehlgeschlagen(AuthenticationException ausnahme) {
        // Bewusst ohne Detail: Es soll nicht erkennbar sein, ob der Benutzername
        // existiert oder nur das Passwort falsch war.
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(new ApiError(HttpStatus.UNAUTHORIZED.value(),
                        "Benutzername oder Passwort ist falsch."));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiError> handleFehlendeEingabe(MethodArgumentNotValidException ausnahme) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(new ApiError(HttpStatus.BAD_REQUEST.value(),
                        "Benutzername und Passwort muessen angegeben werden."));
    }
}
