package ch.clip.shop.product;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;

/** Was beim Anlegen oder Aendern eines Produkts hereinkommt. */
public record ProductRequest(
        @Schema(example = "Kabel") String name,
        @Schema(example = "USB-C auf USB-C, 1 m") String description,
        @Schema(example = "12.90") BigDecimal price) {
}
