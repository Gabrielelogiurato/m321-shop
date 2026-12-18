package ch.clip.shop.order;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.math.BigDecimal;

/**
 * Eine Position einer Bestellung.
 *
 * <p>Name und Preis sind zum Zeitpunkt der Bestellung festgehalten. Ändert
 * der Katalog später den Preis, bleibt die Bestellung so, wie sie
 * abgeschickt wurde — alles andere wäre eine nachträgliche Änderung an einem
 * abgeschlossenen Geschäft.</p>
 */
@Embeddable
public class OrderItem {

    @Column(nullable = false)
    private Long productId;

    @Column(nullable = false)
    private String productName;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal unitPrice;

    @Column(nullable = false)
    private int quantity;

    protected OrderItem() {
        // von JPA benötigt
    }

    public OrderItem(Long productId, String productName, BigDecimal unitPrice, int quantity) {
        this.productId = productId;
        this.productName = productName;
        this.unitPrice = unitPrice;
        this.quantity = quantity;
    }

    public Long getProductId() {
        return productId;
    }

    public String getProductName() {
        return productName;
    }

    public BigDecimal getUnitPrice() {
        return unitPrice;
    }

    public int getQuantity() {
        return quantity;
    }

    public BigDecimal zwischensumme() {
        return unitPrice.multiply(BigDecimal.valueOf(quantity));
    }
}
