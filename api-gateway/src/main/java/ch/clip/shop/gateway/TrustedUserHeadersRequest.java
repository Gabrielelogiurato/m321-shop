package ch.clip.shop.gateway;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import java.util.Collections;
import java.util.Enumeration;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Setzt die Kopfzeilen X-User-Id und X-User-Roles fuer die Weiterleitung an die Services.
 *
 * <p>Wichtig fuer die Sicherheit: Beide Kopfzeilen werden hier vollstaendig
 * ersetzt. Was ein Client selbst mitschickt, wird verworfen. Sonst koennte
 * jemand einfach "X-User-Id: admin" senden und sich so als jemand anderes
 * ausgeben. Die Services duerfen diesen Kopfzeilen nur deshalb vertrauen, weil
 * sie ausschliesslich ueber das Gateway erreichbar sind.</p>
 */
public class TrustedUserHeadersRequest extends HttpServletRequestWrapper {

    public static final String USER_ID_HEADER = "X-User-Id";
    public static final String USER_ROLES_HEADER = "X-User-Roles";

    private final Map<String, String> vertrauenswuerdigeKopfzeilen;

    public TrustedUserHeadersRequest(HttpServletRequest request, String benutzername, List<String> rollen) {
        super(request);
        this.vertrauenswuerdigeKopfzeilen = benutzername == null
                ? Map.of()
                : Map.of(USER_ID_HEADER, benutzername,
                         USER_ROLES_HEADER, String.join(",", rollen));
    }

    @Override
    public String getHeader(String name) {
        if (istBenutzerKopfzeile(name)) {
            return vertrauenswuerdigeKopfzeilen.get(normalisiere(name));
        }
        return super.getHeader(name);
    }

    @Override
    public Enumeration<String> getHeaders(String name) {
        if (istBenutzerKopfzeile(name)) {
            String wert = vertrauenswuerdigeKopfzeilen.get(normalisiere(name));
            return Collections.enumeration(wert == null ? List.of() : List.of(wert));
        }
        return super.getHeaders(name);
    }

    @Override
    public Enumeration<String> getHeaderNames() {
        Set<String> namen = new LinkedHashSet<>();
        Enumeration<String> vorhandene = super.getHeaderNames();
        while (vorhandene.hasMoreElements()) {
            String name = vorhandene.nextElement();
            if (!istBenutzerKopfzeile(name)) {
                namen.add(name);
            }
        }
        namen.addAll(vertrauenswuerdigeKopfzeilen.keySet());
        return Collections.enumeration(namen);
    }

    private boolean istBenutzerKopfzeile(String name) {
        String normalisiert = normalisiere(name);
        return USER_ID_HEADER.equals(normalisiert) || USER_ROLES_HEADER.equals(normalisiert);
    }

    /** Kopfzeilennamen sind laut HTTP nicht case-sensitiv. */
    private String normalisiere(String name) {
        if (USER_ID_HEADER.equalsIgnoreCase(name)) {
            return USER_ID_HEADER;
        }
        if (USER_ROLES_HEADER.equalsIgnoreCase(name)) {
            return USER_ROLES_HEADER;
        }
        return name;
    }
}
