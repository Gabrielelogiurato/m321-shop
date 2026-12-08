package ch.clip.shop.cart;

/** Einheitliche Fehlerantwort des Warenkorbs. */
public record ApiError(int status, String message) {
}
