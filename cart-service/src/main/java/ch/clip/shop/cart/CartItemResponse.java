package ch.clip.shop.cart;

import java.math.BigDecimal;

public record CartItemResponse(Long productId, String productName, BigDecimal unitPrice,
                               int quantity, BigDecimal subtotal) {

    public static CartItemResponse von(CartItem position) {
        return new CartItemResponse(position.getProductId(), position.getProductName(),
                position.getUnitPrice(), position.getQuantity(), position.zwischensumme());
    }
}
