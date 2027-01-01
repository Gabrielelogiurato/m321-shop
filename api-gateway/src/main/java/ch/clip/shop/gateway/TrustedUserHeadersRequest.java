package ch.clip.shop.gateway;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Enumeration;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Hüllt die Anfrage ein und bestimmt die Identitäts-Kopfzeilen allein.
 *
 * <p>Das ist die wichtigste Sicherheitsstelle des Gateways. Die
 * dahinterliegenden Services prüfen kein Token — sie vertrauen der Kopfzeile
 * {@code X-User-Id}. Also darf dort nichts ankommen, was ein Client selbst
 * gesetzt hat.</p>
 *
 * <p>Zwei Fälle, beide abgedeckt:</p>
 * <ul>
 *   <li><b>Gültiges Token:</b> Die Kopfzeilen werden auf den geprüften Wert
 *       gesetzt. Was der Client mitgeschickt hat, wird überschrieben.</li>
 *   <li><b>Kein Token:</b> Die Kopfzeilen werden <b>entfernt</b>. Auch auf
 *       offenen Pfaden wie dem Katalog kommt dann keine erfundene Identität
 *       durch.</li>
 * </ul>
 *
 * <p>Den zweiten Fall braucht es heute streng genommen nicht, weil kein
 * offener Pfad zu einem Service führt, der die Kopfzeile liest. Aber genau
 * darauf will man sich später nicht verlassen müssen.</p>
 */
public class TrustedUserHeadersRequest extends HttpServletRequestWrapper {

    public static final String BENUTZER = "X-User-Id";
    public static final String ROLLEN = "X-User-Roles";

    private static final List<String> VERWALTETE = List.of(BENUTZER, ROLLEN);

    /** Leer, wenn niemand angemeldet ist — dann werden die Kopfzeilen entfernt. */
    private final Map<String, String> eigeneKopfzeilen;

    public TrustedUserHeadersRequest(HttpServletRequest anfrage,
                                     Optional<GeprueftesToken> token) {
        super(anfrage);
        this.eigeneKopfzeilen = token
                .map(geprueft -> Map.of(
                        BENUTZER, geprueft.benutzername(),
                        ROLLEN, String.join(",", geprueft.rollen())))
                .orElseGet(Map::of);
    }

    @Override
    public String getHeader(String name) {
        return istVerwaltet(name) ? eigeneKopfzeilen.get(kanonisch(name)) : super.getHeader(name);
    }

    @Override
    public Enumeration<String> getHeaders(String name) {
        if (!istVerwaltet(name)) {
            return super.getHeaders(name);
        }
        String wert = eigeneKopfzeilen.get(kanonisch(name));
        return Collections.enumeration(wert == null ? List.of() : List.of(wert));
    }

    /**
     * Auch die Liste aller Kopfzeilennamen muss stimmen. Sonst stünde
     * X-User-Id doppelt drin, wenn der Client sie selbst mitgeschickt hat,
     * oder sie bliebe sichtbar, obwohl sie entfernt wurde.
     */
    @Override
    public Enumeration<String> getHeaderNames() {
        List<String> namen = new ArrayList<>();
        for (Enumeration<String> vorhandene = super.getHeaderNames();
             vorhandene.hasMoreElements(); ) {
            String name = vorhandene.nextElement();
            if (!istVerwaltet(name)) {
                namen.add(name);
            }
        }
        namen.addAll(eigeneKopfzeilen.keySet());
        return Collections.enumeration(namen);
    }

    /** HTTP-Kopfzeilennamen unterscheiden nicht zwischen Gross- und Kleinschreibung. */
    private boolean istVerwaltet(String name) {
        return kanonisch(name) != null;
    }

    private String kanonisch(String name) {
        return VERWALTETE.stream()
                .filter(verwaltet -> verwaltet.equalsIgnoreCase(name))
                .findFirst()
                .orElse(null);
    }
}
