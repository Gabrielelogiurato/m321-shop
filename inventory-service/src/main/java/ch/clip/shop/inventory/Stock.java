package ch.clip.shop.inventory;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Der Bestand eines Produkts.
 *
 * <p>Zwei Zahlen statt einer: {@code available} ist das, was noch verkauft
 * werden kann, {@code reserved} das, was für bestehende Bestellungen
 * zurückgelegt ist. Bei einer Reservierung wird nur umgebucht, die Summe
 * bleibt gleich.</p>
 *
 * <p>Mit einer einzigen Zahl liesse sich nicht unterscheiden, ob Ware
 * verkauft oder nur zurückgelegt ist — und ein Storno könnte man nicht
 * sauber zurückbuchen.</p>
 */
@Entity
@Table(name = "stock")
public class Stock {

    @Id
    private Long productId;

    @Column(nullable = false)
    private int available;

    @Column(nullable = false)
    private int reserved;

    protected Stock() {
        // von JPA benötigt
    }

    public Stock(Long productId, int available) {
        this.productId = productId;
        this.available = available;
        this.reserved = 0;
    }

    public Long getProductId() {
        return productId;
    }

    public int getAvailable() {
        return available;
    }

    public int getReserved() {
        return reserved;
    }

    /** Gesamtbestand im Lager: verfügbar plus reserviert. */
    public int gesamt() {
        return available + reserved;
    }

    /**
     * Prüft, ob die Menge reserviert werden könnte, ohne etwas zu buchen.
     *
     * <p>Wird gebraucht, um erst alle Positionen einer Bestellung zu prüfen
     * und erst danach zu buchen.</p>
     */
    public boolean kannReservieren(int menge) {
        return menge > 0 && menge <= available;
    }

    /** Bucht die Menge von verfügbar nach reserviert um. */
    public void reserviere(int menge) {
        pruefePositiv(menge);
        if (menge > available) {
            throw new InsufficientStockException(productId, available, menge);
        }
        available -= menge;
        reserved += menge;
    }

    /** Bucht zurück, zum Beispiel wenn eine Bestellung storniert wird. */
    public void gibFrei(int menge) {
        pruefePositiv(menge);
        if (menge > reserved) {
            throw new InsufficientStockException(productId, reserved, menge);
        }
        reserved -= menge;
        available += menge;
    }

    /**
     * Setzt den verfügbaren Bestand neu, etwa nach einer Lieferung.
     *
     * <p>Reservierte Mengen bleiben unberührt: Sie gehören zu Bestellungen,
     * die es weiterhin gibt.</p>
     */
    public void setzeVerfuegbar(int menge) {
        if (menge < 0) {
            throw new InvalidQuantityException(menge);
        }
        this.available = menge;
    }

    private void pruefePositiv(int menge) {
        if (menge <= 0) {
            throw new InvalidQuantityException(menge);
        }
    }
}
