package ch.clip.shop.gateway;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import java.util.Optional;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Liest das Token aus der Kopfzeile und legt die Identität im SecurityContext ab.
 *
 * <p>Läuft bei jeder Anfrage genau einmal. Ist kein Token da oder ist es
 * ungültig, passiert hier nichts weiter — die Entscheidung, ob das ein
 * Problem ist, trifft danach {@link SecurityConfig} anhand des Pfades. Der
 * Katalog ist schliesslich auch ohne Anmeldung lesbar.</p>
 */
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final String KOPFZEILE = "Authorization";
    private static final String PRAEFIX = "Bearer ";

    private final JwtService jwt;

    public JwtAuthenticationFilter(JwtService jwt) {
        this.jwt = jwt;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest anfrage, HttpServletResponse antwort,
                                    FilterChain kette) throws ServletException, IOException {
        Optional<GeprueftesToken> token = leseToken(anfrage).flatMap(jwt::pruefe);

        if (token.isEmpty()) {
            // Ohne gültiges Token bleibt der SecurityContext leer. Die Anfrage
            // wird trotzdem weitergereicht — der Katalog ist ja offen. Aber
            // umgehüllt wird sie auch dann, damit eine selbst gesetzte
            // X-User-Id entfernt wird statt durchzukommen.
            kette.doFilter(new TrustedUserHeadersRequest(anfrage, Optional.empty()), antwort);
            return;
        }

        List<SimpleGrantedAuthority> rollen = token.get().rollen().stream()
                .map(rolle -> new SimpleGrantedAuthority("ROLE_" + rolle))
                .toList();

        UsernamePasswordAuthenticationToken identitaet =
                new UsernamePasswordAuthenticationToken(token.get().benutzername(), null, rollen);
        identitaet.setDetails(new WebAuthenticationDetailsSource().buildDetails(anfrage));
        SecurityContextHolder.getContext().setAuthentication(identitaet);

        // Ab hier trägt die Anfrage die geprüfte Identität — und nur die.
        kette.doFilter(new TrustedUserHeadersRequest(anfrage, token), antwort);
    }

    private Optional<String> leseToken(HttpServletRequest anfrage) {
        String kopfzeile = anfrage.getHeader(KOPFZEILE);
        if (kopfzeile == null || !kopfzeile.startsWith(PRAEFIX)) {
            return Optional.empty();
        }
        return Optional.of(kopfzeile.substring(PRAEFIX.length()));
    }
}
