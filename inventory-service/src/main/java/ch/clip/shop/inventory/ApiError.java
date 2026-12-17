package ch.clip.shop.inventory;

import java.time.Instant;

/** Einheitliche Fehlerantwort, damit der Aufrufer nicht raten muss. */
public record ApiError(int status, String error, String message, Instant timestamp) {

    public static ApiError von(int status, String error, String message) {
        return new ApiError(status, error, message, Instant.now());
    }
}
