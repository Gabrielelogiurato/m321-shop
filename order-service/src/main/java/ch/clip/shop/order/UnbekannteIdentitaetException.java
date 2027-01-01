package ch.clip.shop.order;

/** Die Kopfzeile X-User-Id fehlt oder ist leer. */
public class UnbekannteIdentitaetException extends RuntimeException {

    public UnbekannteIdentitaetException() {
        super("Die Kopfzeile X-User-Id fehlt oder ist leer.");
    }
}
