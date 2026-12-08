package ch.clip.shop.gateway;

/** Einheitliche Fehlerantwort des Gateways. */
public record ApiError(int status, String message) {
}
