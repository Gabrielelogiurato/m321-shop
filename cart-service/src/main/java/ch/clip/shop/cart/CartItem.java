package ch.clip.shop.cart;

import java.math.BigDecimal;

/**
 * Eine Position im Warenkorb.
 *
 * <p>Name und Preis werden beim Hinzufuegen aus dem Katalog kopiert. So
 * bleibt der Warenkorb lesbar, auch wenn der Katalog gerade nicht erreichbar
 * ist, und ein spaeterer Preiswechsel aendert nicht rueckwirkend die Summe
 * eines bestehenden Warenkorbs.</p>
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

    void erhoeheMenge(int zusaetzlich) {
        this.quantity += zusaetzlich;
    }

    void uebernimmPreisUndNamen(String name, BigDecimal preis) {
        this.productName = name;
        this.unitPrice = preis;
    }

    /** Preis mal Menge. */
    public BigDecimal zwischensumme() {
        return unitPrice.multiply(BigDecimal.valueOf(quantity));
    }
}
