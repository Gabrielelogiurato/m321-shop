package ch.clip.shop.product;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;

/**
 * Ein Produkt im Katalog.
 *
 * <p>Der Preis ist ein {@link BigDecimal} und in der Datenbank ein
 * {@code numeric(10,2)}. Fliesskomma waere hier falsch: 0.1 + 0.2 ergibt mit
 * {@code double} nicht 0.3, und bei Geld faellt das irgendwann auf.</p>
 */
@Entity
@Table(name = "product")
public class Product {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String name;

    @Column(length = 500)
    private String description;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal price;

    protected Product() {
        // von JPA benoetigt
    }

    public Product(String name, String description, BigDecimal price) {
        this.name = name;
        this.description = description;
        this.price = price;
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public BigDecimal getPrice() {
        return price;
    }

    /** Uebernimmt neue Werte. Die Pruefung passiert vorher im Service. */
    public void aktualisiere(String name, String description, BigDecimal price) {
        this.name = name;
        this.description = description;
        this.price = price;
    }
}
