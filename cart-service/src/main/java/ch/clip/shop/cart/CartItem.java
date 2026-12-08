package ch.clip.shop.cart;

import java.math.BigDecimal;

/**
 * Eine Position im Warenkorb. Name und Preis werden beim Hinzufuegen aus dem
 * Produktkatalog kopiert, damit der Warenkorb auch lesbar bleibt, wenn der
 * Katalog gerade nicht erreichbar ist.
 */
public class CartItem {

    private Long productId;
    private String productName;
    private BigDecimal unitPrice;
    private int quantity;

    protected CartItem() {
        // von Spring Data MongoDB benoetigt
    }

    public CartItem(Long productId, String productName, BigDecimal unitPrice, int quantity) {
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

    void erhoeheMenge(int zusaetzlicheMenge) {
        this.quantity += zusaetzlicheMenge;
    }

    void aktualisierePreis(String productName, BigDecimal unitPrice) {
        this.productName = productName;
        this.unitPrice = unitPrice;
    }

    /** Zwischensumme dieser Position: Einzelpreis mal Menge. */
    public BigDecimal zwischensumme() {
        return unitPrice.multiply(BigDecimal.valueOf(quantity));
    }
}
