package ch.clip.shop.cart;

/** Eingabe beim Hinzufuegen einer Position. */
public record AddItemRequest(Long productId, int quantity) {
}
