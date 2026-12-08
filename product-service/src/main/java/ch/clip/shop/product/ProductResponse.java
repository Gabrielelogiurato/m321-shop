package ch.clip.shop.product;

import java.math.BigDecimal;

/** Ausgabe an die Aufrufer. Entkoppelt die REST-Schnittstelle von der Entitaet. */
public record ProductResponse(Long id, String name, String description, BigDecimal price) {

    public static ProductResponse von(Product product) {
        return new ProductResponse(product.getId(), product.getName(),
                product.getDescription(), product.getPrice());
    }
}
