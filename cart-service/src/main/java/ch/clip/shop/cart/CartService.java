package ch.clip.shop.cart;

import org.springframework.stereotype.Service;

/**
 * Fachlogik rund um den Warenkorb.
 *
 * <p>Die Reihenfolge ist wichtig: Erst wird die Menge geprüft, dann der
 * Katalog gefragt, und erst danach etwas gespeichert. Wäre es umgekehrt,
 * würde ein ausgefallener Katalog einen halb geänderten Warenkorb
 * hinterlassen.</p>
 */
@Service
public class CartService {

    private final CartRepository repository;
    private final ProductCatalog katalog;

    public CartService(CartRepository repository, ProductCatalog katalog) {
        this.repository = repository;
        this.katalog = katalog;
    }

    public CartResponse findByUserId(String userId) {
        return CartResponse.von(ladeOderLegeAn(userId));
    }

    public CartResponse addItem(String userId, AddItemRequest anfrage) {
        int menge = anfrage.quantity() == null ? 0 : anfrage.quantity();
        if (menge < 1) {
            // Zuerst prüfen, damit bei Menge 0 gar kein Katalogaufruf nötig ist.
            throw new InvalidQuantityException(menge);
        }

        ProductResponse produkt = katalog.findById(anfrage.productId());

        Cart warenkorb = ladeOderLegeAn(userId);
        warenkorb.fuegeHinzu(produkt.id(), produkt.name(), produkt.price(), menge);
        return CartResponse.von(repository.save(warenkorb));
    }

    public CartResponse removeItem(String userId, Long productId) {
        Cart warenkorb = ladeOderLegeAn(userId);
        warenkorb.entferne(productId);
        return CartResponse.von(repository.save(warenkorb));
    }

    public void clear(String userId) {
        Cart warenkorb = ladeOderLegeAn(userId);
        warenkorb.leere();
        repository.save(warenkorb);
    }

    /**
     * Wer noch nie etwas hineingelegt hat, bekommt einen leeren Warenkorb
     * statt eines 404. Ein leerer Warenkorb ist kein Fehler.
     */
    private Cart ladeOderLegeAn(String userId) {
        return repository.findById(userId).orElseGet(() -> new Cart(userId));
    }
}
