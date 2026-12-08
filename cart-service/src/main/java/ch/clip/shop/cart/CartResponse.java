package ch.clip.shop.cart;

import java.math.BigDecimal;
import java.util.List;

public record CartResponse(String userId, List<CartItemResponse> items, BigDecimal total) {

    public static CartResponse von(Cart warenkorb) {
        return new CartResponse(warenkorb.getUserId(),
                warenkorb.getItems().stream().map(CartItemResponse::von).toList(),
                warenkorb.total());
    }
}
