package ch.clip.shop.gateway;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Übersetzt Anmeldefehler in HTTP-Statuscodes. */
@RestControllerAdvice(assignableTypes = AuthController.class)
public class AuthExceptionHandler {

    /**
     * Immer dieselbe Meldung, egal ob der Benutzer nicht existiert oder das
     * Passwort falsch ist. Wer den Unterschied sieht, kann sonst gültige
     * Benutzernamen durchprobieren.
     */
    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ApiError> anmeldungFehlgeschlagen(AuthenticationException fehler) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(ApiError.von(401, "Unauthorized",
                        "Benutzername oder Passwort ist falsch."));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiError> unvollstaendig(MethodArgumentNotValidException fehler) {
        return ResponseEntity.badRequest()
                .body(ApiError.von(400, "Bad Request",
                        "Benutzername und Passwort dürfen nicht leer sein."));
    }
}
