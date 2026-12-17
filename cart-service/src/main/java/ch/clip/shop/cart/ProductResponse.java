package ch.clip.shop.cart;

import java.math.BigDecimal;

/** Was der product-service über ein Produkt zurückgibt. */
public record ProductResponse(Long id, String name, String description, BigDecimal price) {
}
