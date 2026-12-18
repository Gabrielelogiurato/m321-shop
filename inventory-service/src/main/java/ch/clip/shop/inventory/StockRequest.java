package ch.clip.shop.inventory;

import io.swagger.v3.oas.annotations.media.Schema;

/** Der neue verfügbare Bestand eines Produkts. */
public record StockRequest(@Schema(example = "50") Integer available) {
}
