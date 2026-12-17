package ch.clip.shop.cart;

/** Der Katalog antwortet nicht. Der Warenkorb bleibt unveraendert. */
public class ProductCatalogUnavailableException extends RuntimeException {

    public ProductCatalogUnavailableException(Throwable ursache) {
        super("Der Produktkatalog ist gerade nicht erreichbar. "
                + "Bitte später nochmals versuchen.", ursache);
    }
}
