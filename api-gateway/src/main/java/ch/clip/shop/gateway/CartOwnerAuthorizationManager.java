package ch.clip.shop.gateway;

import java.util.function.Supplier;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.authorization.AuthorizationManager;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;

/**
 * Regel fuer /carts/{userId}: Jede Person darf nur den eigenen Warenkorb sehen
 * und aendern. Die Rolle ADMIN darf jeden Warenkorb sehen.
 *
 * <p>Ohne diese Regel koennte jede angemeldete Person mit
 * GET /carts/jemand-anders fremde Warenkoerbe lesen.</p>
 */
public class CartOwnerAuthorizationManager
        implements AuthorizationManager<RequestAuthorizationContext> {

    private static final String PFADVARIABLE = "userId";
    private static final String ADMIN = "ROLE_ADMIN";

    @Override
    public AuthorizationDecision check(Supplier<Authentication> authentifizierung,
                                       RequestAuthorizationContext kontext) {
        Authentication benutzer = authentifizierung.get();
        if (benutzer == null || !benutzer.isAuthenticated()) {
            return new AuthorizationDecision(false);
        }
        String angefragterBenutzer = kontext.getVariables().get(PFADVARIABLE);
        boolean istAdmin = benutzer.getAuthorities().stream()
                .anyMatch(rolle -> ADMIN.equals(rolle.getAuthority()));
        boolean istEigenerWarenkorb = benutzer.getName().equals(angefragterBenutzer);
        return new AuthorizationDecision(istAdmin || istEigenerWarenkorb);
    }
}
