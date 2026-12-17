package ch.clip.shop.order;

import io.swagger.v3.oas.annotations.media.Schema;

/** Der gewünschte neue Status einer Bestellung. */
public record StatusRequest(@Schema(example = "BEZAHLT") OrderStatus status) {
}
