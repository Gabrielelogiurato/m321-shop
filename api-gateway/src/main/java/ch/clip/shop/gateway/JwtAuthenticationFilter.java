package ch.clip.shop.gateway;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Prueft bei jeder Anfrage die Kopfzeile "Authorization: Bearer ...".
 *
 * <p>Ist ein gueltiges Token dabei, wird der Benutzer im SecurityContext
 * hinterlegt; Spring Security entscheidet danach ueber den Zugriff. Fehlt das
 * Token oder ist es ungueltig, laeuft die Anfrage ohne Benutzer weiter und
 * wird fuer geschuetzte Pfade mit 401 abgewiesen.</p>
 *
 * <p>Der Filter ist bewusst keine @Component: Spring Boot wuerde einen
 * Filter-Bean zusaetzlich direkt im Servlet-Container registrieren, wodurch
 * er ausserhalb der Security-Kette liefe. Er wird in {@link SecurityConfig}
 * erzeugt und dort in die Kette gehaengt.</p>
 *
 * <p>In jedem Fall wird die Anfrage so umgehuellt, dass die Services nur die
 * vom Gateway gesetzten Kopfzeilen X-User-Id und X-User-Roles sehen.</p>
 */
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(JwtAuthenticationFilter.class);
    private static final String AUTHORIZATION_HEADER = "Authorization";
    private static final String BEARER_PRAEFIX = "Bearer ";

    private final JwtService jwtService;

    public JwtAuthenticationFilter(JwtService jwtService) {
        this.jwtService = jwtService;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        String benutzername = null;
        List<String> rollen = List.of();

        String token = leseToken(request);
        if (token != null) {
            try {
                Claims claims = jwtService.readClaims(token);
                benutzername = claims.getSubject();
                rollen = jwtService.readRoles(claims);
                setzeAuthentifizierung(request, benutzername, rollen);
            } catch (JwtException | IllegalArgumentException ungueltig) {
                // Kein Abbruch: Spring Security entscheidet gleich, ob der Pfad
                // ueberhaupt ein Token braucht.
                log.debug("Ungueltiges Token abgewiesen: {}", ungueltig.getMessage());
                SecurityContextHolder.clearContext();
                benutzername = null;
            }
        }

        chain.doFilter(new TrustedUserHeadersRequest(request, benutzername, rollen), response);
    }

    private String leseToken(HttpServletRequest request) {
        String kopfzeile = request.getHeader(AUTHORIZATION_HEADER);
        if (kopfzeile == null || !kopfzeile.startsWith(BEARER_PRAEFIX)) {
            return null;
        }
        String token = kopfzeile.substring(BEARER_PRAEFIX.length()).trim();
        return token.isEmpty() ? null : token;
    }

    private void setzeAuthentifizierung(HttpServletRequest request, String benutzername,
                                        List<String> rollen) {
        var berechtigungen = rollen.stream()
                .map(rolle -> new SimpleGrantedAuthority("ROLE_" + rolle))
                .toList();
        var authentifizierung =
                new UsernamePasswordAuthenticationToken(benutzername, null, berechtigungen);
        authentifizierung.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
        SecurityContextHolder.getContext().setAuthentication(authentifizierung);
    }
}
