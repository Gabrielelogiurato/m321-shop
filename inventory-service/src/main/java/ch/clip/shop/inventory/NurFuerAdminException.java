package ch.clip.shop.inventory;

/** Der Aufruf braucht die Rolle ADMIN. */
public class NurFuerAdminException extends RuntimeException {

    public NurFuerAdminException() {
        super("Den Lagerbestand darf nur die Rolle ADMIN ändern.");
    }
}
