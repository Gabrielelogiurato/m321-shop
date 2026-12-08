package ch.clip.shop.cart;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * Der Warenkorb einer Kundin oder eines Kunden.
 *
 * <p>In MongoDB ist das genau ein Dokument pro Benutzer: die Positionen liegen
 * eingebettet darin. Deshalb braucht es weder einen Join noch eine zweite
 * Tabelle, und der ganze Warenkorb wird mit einem Zugriff gelesen.</p>
 */
@Document(collection = "cart")
public class Cart {

    @Id
    private String userId;

    // Nicht final: Spring Data MongoDB befuellt das Feld beim Laden per Reflexion.
    private List<CartItem> items = new ArrayList<>();

    protected Cart() {
        // von Spring Data MongoDB benoetigt
    }

    public Cart(String userId) {
        this.userId = userId;
    }

    public String getUserId() {
        return userId;
    }

    /** Nur zum Lesen: Aenderungen laufen ueber addItem, removeItem und clear. */
    public List<CartItem> getItems() {
        return List.copyOf(items);
    }

    /**
     * Legt eine Position in den Warenkorb. Liegt das Produkt schon darin, wird
     * die Menge erhoeht und der Preis auf den aktuellen Katalogpreis gesetzt.
     */
    public void addItem(Long productId, String productName, BigDecimal unitPrice, int quantity) {
        if (quantity <= 0) {
            throw new InvalidQuantityException(quantity);
        }
        Optional<CartItem> vorhanden = findePosition(productId);
        if (vorhanden.isPresent()) {
            vorhanden.get().erhoeheMenge(quantity);
            vorhanden.get().aktualisierePreis(productName, unitPrice);
        } else {
            items.add(new CartItem(productId, productName, unitPrice, quantity));
        }
    }

    /** @return true, wenn die Position vorhanden war und entfernt wurde. */
    public boolean removeItem(Long productId) {
        return items.removeIf(position -> position.getProductId().equals(productId));
    }

    public void clear() {
        items.clear();
    }

    /** Summe aller Positionen, immer auf zwei Nachkommastellen gerundet. */
    public BigDecimal total() {
        return items.stream()
                .map(CartItem::zwischensumme)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);
    }

    public boolean isEmpty() {
        return items.isEmpty();
    }

    private Optional<CartItem> findePosition(Long productId) {
        return items.stream()
                .filter(position -> position.getProductId().equals(productId))
                .findFirst();
    }
}
