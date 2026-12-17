package ch.clip.shop.order;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record OrderResponse(Long id, String userId, List<OrderItemResponse> items,
                            BigDecimal total, OrderStatus status, Instant createdAt) {

    public static OrderResponse von(Order bestellung) {
        return new OrderResponse(
                bestellung.getId(),
                bestellung.getUserId(),
                bestellung.getItems().stream().map(OrderItemResponse::von).toList(),
                bestellung.summe(),
                bestellung.getStatus(),
                bestellung.getCreatedAt());
    }
}
