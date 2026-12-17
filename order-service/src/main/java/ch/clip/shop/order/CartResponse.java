package ch.clip.shop.order;

import java.math.BigDecimal;
import java.util.List;

/** Der Warenkorb, wie der cart-service ihn liefert. */
public record CartResponse(String userId, List<CartItemResponse> items, BigDecimal total) {
}
