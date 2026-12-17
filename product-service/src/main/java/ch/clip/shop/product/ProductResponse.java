package ch.clip.shop.product;

import java.math.BigDecimal;

/** Was nach aussen geht. Die Entity selbst bleibt im Service. */
public record ProductResponse(Long id, String name, String description, BigDecimal price) {

    public static ProductResponse von(Product produkt) {
        return new ProductResponse(produkt.getId(), produkt.getName(),
                produkt.getDescription(), produkt.getPrice());
    }
}
