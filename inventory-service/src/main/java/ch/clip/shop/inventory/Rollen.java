package ch.clip.shop.inventory;

import java.util.Arrays;
import java.util.List;

/**
 * Liest die Rollen aus der Kopfzeile {@code X-User-Roles}.
 *
 * <p>Diese Kopfzeile setzt das Gateway nach der Prüfung des Tokens. Ein
 * Client kann sie nicht fälschen: Das Gateway ersetzt sie immer durch den
 * geprüften Wert und entfernt sie, wenn niemand angemeldet ist.</p>
 *
 * <p><b>Warum prüfen wir hier nochmals, obwohl das Gateway es schon tut?</b>
 * Das ist eine bewusste Ausnahme von unserer Regel «geprüft wird nur am
 * Gateway» — und sie gilt nur für den einen Endpunkt, der den Lagerbestand
 * verändert. Der Gedanke ist ein zweites Schloss: Wäre die Routing-Regel im
 * Gateway einmal falsch oder würde der Service-Port versehentlich
 * veröffentlicht, bliebe der Bestand trotzdem geschützt. Für die lesenden
 * Endpunkte verzichten wir darauf, weil dort nichts kaputtgehen kann.</p>
 */
public final class Rollen {

    public static final String KOPFZEILE = "X-User-Roles";
    private static final String ADMIN = "ADMIN";

    private Rollen() {
        // reine Hilfsklasse
    }

    public static List<String> aus(String kopfzeile) {
        if (kopfzeile == null || kopfzeile.isBlank()) {
            return List.of();
        }
        return Arrays.stream(kopfzeile.split(","))
                .map(String::trim)
                .filter(rolle -> !rolle.isEmpty())
                .toList();
    }

    public static boolean enthaeltAdmin(String kopfzeile) {
        return aus(kopfzeile).contains(ADMIN);
    }

    /** Wirft, wenn die Rolle ADMIN fehlt. */
    public static void verlangeAdmin(String kopfzeile) {
        if (!enthaeltAdmin(kopfzeile)) {
            throw new NurFuerAdminException();
        }
    }
}
