package ch.clip.shop.product;

/** Wird geworfen, wenn die fachlichen Regeln fuer ein Produkt verletzt sind. */
public class InvalidProductException extends RuntimeException {

    public InvalidProductException(String meldung) {
        super(meldung);
    }
}
