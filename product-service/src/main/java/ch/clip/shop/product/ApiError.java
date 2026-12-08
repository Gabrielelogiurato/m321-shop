package ch.clip.shop.product;

/** Einheitliche Fehlerantwort des Produktkatalogs. */
public record ApiError(int status, String message) {
}
