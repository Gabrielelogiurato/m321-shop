package ch.clip.shop.cart;

/**
 * Wird vom Fallback des Circuit Breakers geworfen, wenn der product-service
 * nicht erreichbar oder zu langsam ist.
 */
public class ProductCatalogUnavailableException extends RuntimeException {

    public ProductCatalogUnavailableException(Throwable ursache) {
        super("Der Produktkatalog ist zurzeit nicht erreichbar.", ursache);
    }
}
