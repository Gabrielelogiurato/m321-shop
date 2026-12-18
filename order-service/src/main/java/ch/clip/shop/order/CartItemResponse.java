package ch.clip.shop.order;

import java.math.BigDecimal;

/** Eine Position, wie der cart-service sie liefert. */
public record CartItemResponse(Long productId, String productName,
                               BigDecimal unitPrice, int quantity, BigDecimal subtotal) {
}
