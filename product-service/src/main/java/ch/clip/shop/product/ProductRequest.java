package ch.clip.shop.product;

import java.math.BigDecimal;

/** Eingabe beim Anlegen und Aendern eines Produkts. */
public record ProductRequest(String name, String description, BigDecimal price) {
}
