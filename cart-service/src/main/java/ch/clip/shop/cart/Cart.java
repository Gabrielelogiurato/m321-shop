package ch.clip.shop.cart;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * Der Warenkorb einer Person. Genau ein Dokument pro Benutzer-Id.
 *
 * <p>Die Benutzer-Id ist zugleich die Id des Dokuments. Dadurch gibt es pro
 * Person automatisch hoechstens einen Warenkorb, ohne eigene Pruefung.</p>
 *
 * <p>Die Rechenregeln stehen hier und nicht im Service, damit sie sich ohne
 * Spring und ohne Datenbank testen lassen.</p>
 */
@Document(collection = "carts")
public class Cart {

    @Id
    private String userId;

    // Bewusst nicht final: Spring Data MongoDB befuellt das Feld beim Laden
    // ueber Reflexion. Mit final bliebe der Warenkorb nach dem Laden leer.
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

    /** Kopie, damit niemand von aussen an der Liste vorbei Positionen einfuegt. */
    public List<CartItem> getItems() {
        return List.copyOf(items);
    }

    /**
     * Legt ein Produkt in den Warenkorb.
     *
     * <p>Liegt es schon drin, wird die Menge erhoeht statt eine zweite
     * Position angelegt. Name und Preis werden dabei aufgefrischt: Der
     * Katalog ist die Quelle der Wahrheit, und beim erneuten Hinzufuegen
     * haben wir gerade aktuelle Werte zur Hand.</p>
     */
    public void fuegeHinzu(Long productId, String name, BigDecimal preis, int menge) {
        if (menge < 1) {
            throw new InvalidQuantityException(menge);
        }

        Optional<CartItem> vorhanden = findePosition(productId);
        if (vorhanden.isPresent()) {
            vorhanden.get().uebernimmPreisUndNamen(name, preis);
            vorhanden.get().erhoeheMenge(menge);
        } else {
            items.add(new CartItem(productId, name, preis, menge));
        }
    }

    public void entferne(Long productId) {
        CartItem position = findePosition(productId)
                .orElseThrow(() -> new CartItemNotFoundException(productId));
        items.remove(position);
    }

    public void leere() {
        items.clear();
    }

    /**
     * Summe aller Positionen, auf zwei Nachkommastellen gerundet.
     *
     * <p>Gerundet wird erst am Schluss, nicht pro Position. Wuerde man jede
     * Zwischensumme einzeln runden, waeren die Rundungsfehler aufaddiert
     * groesser.</p>
     */
    public BigDecimal summe() {
        return items.stream()
                .map(CartItem::zwischensumme)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);
    }

    public boolean istLeer() {
        return items.isEmpty();
    }

    private Optional<CartItem> findePosition(Long productId) {
        return items.stream()
                .filter(position -> position.getProductId().equals(productId))
                .findFirst();
    }
}
