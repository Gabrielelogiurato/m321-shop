package ch.clip.shop.order;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Eine Bestellung mit ihren Positionen.
 *
 * <p>Die Positionen liegen als ElementCollection in einer eigenen Tabelle.
 * Sie gehören ausschliesslich zu dieser Bestellung und haben kein Leben
 * ohne sie — darum keine eigene Entity mit eigener Id.</p>
 */
@Entity
@Table(name = "orders")
public class Order {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String userId;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "order_item", joinColumns = @JoinColumn(name = "order_id"))
    private List<OrderItem> items = new ArrayList<>();

    @Column(nullable = false)
    private Instant createdAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private OrderStatus status;

    protected Order() {
        // von JPA benötigt
    }

    public Order(String userId, List<OrderItem> items, Instant createdAt) {
        this.userId = userId;
        this.items = new ArrayList<>(items);
        this.createdAt = createdAt;
        this.status = OrderStatus.NEU;
    }

    public Long getId() {
        return id;
    }

    public String getUserId() {
        return userId;
    }

    public List<OrderItem> getItems() {
        return List.copyOf(items);
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public OrderStatus getStatus() {
        return status;
    }

    /**
     * Summe aller Positionen, auf zwei Nachkommastellen gerundet.
     *
     * <p>Gerundet wird erst am Schluss, nicht pro Position: Sonst würden sich
     * die Rundungsfehler aufaddieren.</p>
     */
    public BigDecimal summe() {
        return items.stream()
                .map(OrderItem::zwischensumme)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, java.math.RoundingMode.HALF_UP);
    }

    public boolean gehoert(String userId) {
        return this.userId.equals(userId);
    }

    /**
     * Wechselt den Status, wenn der Übergang erlaubt ist.
     *
     * <p>Die Prüfung steht hier und nicht im Service: Dadurch kann niemand
     * den Status an der Regel vorbei setzen, egal von wo er die Bestellung
     * in der Hand hat.</p>
     */
    public void wechsleStatusZu(OrderStatus neuerStatus) {
        if (!status.darfWechselnNach(neuerStatus)) {
            throw new InvalidStatusChangeException(status, neuerStatus);
        }
        this.status = neuerStatus;
    }
}
