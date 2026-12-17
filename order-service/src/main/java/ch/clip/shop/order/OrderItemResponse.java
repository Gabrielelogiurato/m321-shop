package ch.clip.shop.order;

import java.math.BigDecimal;

public record OrderItemResponse(Long productId, String productName,
                                BigDecimal unitPrice, int quantity, BigDecimal subtotal) {

    public static OrderItemResponse von(OrderItem position) {
        return new OrderItemResponse(position.getProductId(), position.getProductName(),
                position.getUnitPrice(), position.getQuantity(), position.zwischensumme());
    }
}
