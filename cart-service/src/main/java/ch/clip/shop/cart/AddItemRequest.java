package ch.clip.shop.cart;

import io.swagger.v3.oas.annotations.media.Schema;

/** Was beim Hinzufügen einer Position hereinkommt. */
public record AddItemRequest(
        @Schema(example = "1") Long productId,
        @Schema(example = "2") Integer quantity) {
}
