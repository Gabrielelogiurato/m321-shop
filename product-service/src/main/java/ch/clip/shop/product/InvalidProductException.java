package ch.clip.shop.product;

/** Wird geworfen, wenn Name oder Preis fachlich nicht zulaessig sind. */
public class InvalidProductException extends RuntimeException {

    public InvalidProductException(String meldung) {
        super(meldung);
    }
}
