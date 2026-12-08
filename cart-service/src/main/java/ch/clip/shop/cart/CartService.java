package ch.clip.shop.cart;

import org.springframework.stereotype.Service;

/**
 * Fachlogik des Warenkorbs.
 *
 * <p>Der Service holt den Warenkorb aus MongoDB, laesst {@link Cart} die
 * Rechenarbeit machen und speichert das Ergebnis wieder. Produktname und
 * Preis kommen beim Hinzufuegen aus dem Produktkatalog.</p>
 */
@Service
public class CartService {

    private final CartRepository repository;
    private final ProductCatalog katalog;

    public CartService(CartRepository repository, ProductCatalog katalog) {
        this.repository = repository;
        this.katalog = katalog;
    }

    public CartResponse getCart(String userId) {
        return CartResponse.von(ladeOderErzeuge(userId));
    }

    public CartResponse addItem(String userId, AddItemRequest request) {
        // Zuerst die Menge pruefen: eine ungueltige Eingabe soll den
        // product-service gar nicht erst beschaeftigen.
        if (request.quantity() <= 0) {
            throw new InvalidQuantityException(request.quantity());
        }

        ProductResponse produkt = katalog.findById(request.productId());

        Cart warenkorb = ladeOderErzeuge(userId);
        warenkorb.addItem(produkt.id(), produkt.name(), produkt.price(), request.quantity());
        return CartResponse.von(repository.save(warenkorb));
    }

    public CartResponse removeItem(String userId, Long productId) {
        Cart warenkorb = ladeOderErzeuge(userId);
        if (!warenkorb.removeItem(productId)) {
            throw new CartItemNotFoundException(productId);
        }
        return CartResponse.von(repository.save(warenkorb));
    }

    public CartResponse clear(String userId) {
        Cart warenkorb = ladeOderErzeuge(userId);
        warenkorb.clear();
        return CartResponse.von(repository.save(warenkorb));
    }

    /** Wer noch nie etwas bestellt hat, bekommt einen leeren Warenkorb statt eines Fehlers. */
    private Cart ladeOderErzeuge(String userId) {
        return repository.findById(userId).orElseGet(() -> new Cart(userId));
    }
}
