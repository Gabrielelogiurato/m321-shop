package ch.clip.shop.gateway;

import java.util.function.Supplier;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.authorization.AuthorizationManager;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;

/**
 * Regel für {@code /carts/{userId}}: Jede Person sieht nur ihren eigenen
 * Warenkorb. Die Rolle ADMIN darf jeden sehen.
 *
 * <p>Eine Rollenprüfung allein genügt hier nicht: Anna und Bruno haben
 * dieselbe Rolle. Entscheidend ist, ob der Name im Pfad zum Namen im Token
 * passt. Ohne diese Regel könnte jede angemeldete Person mit
 * {@code GET /carts/bruno} einen fremden Warenkorb lesen.</p>
 */
public class CartOwnerAuthorizationManager
        implements AuthorizationManager<RequestAuthorizationContext> {

    private static final String PFADVARIABLE = "userId";
    private static final String ADMIN = "ROLE_ADMIN";

    @Override
    public AuthorizationDecision check(Supplier<Authentication> angemeldet,
                                       RequestAuthorizationContext kontext) {
        Authentication person = angemeldet.get();
        if (person == null || !person.isAuthenticated()) {
            return new AuthorizationDecision(false);
        }

        String angefragter = kontext.getVariables().get(PFADVARIABLE);
        boolean istAdmin = person.getAuthorities().stream()
                .anyMatch(rolle -> ADMIN.equals(rolle.getAuthority()));
        boolean istEigener = person.getName().equals(angefragter);

        return new AuthorizationDecision(istAdmin || istEigener);
    }
}
