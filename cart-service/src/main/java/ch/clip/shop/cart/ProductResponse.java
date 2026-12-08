package ch.clip.shop.cart;

import java.math.BigDecimal;

/** Das, was der product-service zu einem Produkt zurueckgibt. */
public record ProductResponse(Long id, String name, String description, BigDecimal price) {
}
