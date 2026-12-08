package ch.clip.shop.gateway;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import javax.crypto.SecretKey;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Stellt Tokens aus und prueft sie wieder.
 *
 * <p>Verwendet wird HS256: derselbe geheime Schluessel signiert und prueft.
 * Das reicht hier, weil nur das Gateway Tokens ausstellt und prueft.</p>
 */
@Service
public class JwtService {

    private static final Logger log = LoggerFactory.getLogger(JwtService.class);
    private static final String ROLLEN_CLAIM = "roles";

    private final SecretKey schluessel;
    private final JwtProperties einstellungen;

    public JwtService(JwtProperties einstellungen) {
        this.einstellungen = einstellungen;
        this.schluessel = erzeugeSchluessel(einstellungen.secret());
    }

    private SecretKey erzeugeSchluessel(String secret) {
        if (secret == null || secret.isBlank()) {
            log.warn("JWT_SECRET ist nicht gesetzt. Fuer diesen Start wird ein zufaelliger "
                    + "Schluessel erzeugt; nach einem Neustart sind alle Tokens ungueltig.");
            return Jwts.SIG.HS256.key().build();
        }
        // HS256 verlangt mindestens 256 Bit, also 32 Zeichen.
        if (secret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException("JWT_SECRET muss mindestens 32 Zeichen lang sein.");
        }
        return io.jsonwebtoken.security.Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    /** Stellt ein Token fuer einen angemeldeten Benutzer aus. */
    public String createToken(String benutzername, List<String> rollen) {
        Instant jetzt = Instant.now();
        return Jwts.builder()
                .subject(benutzername)
                .claim(ROLLEN_CLAIM, rollen)
                .issuer(einstellungen.issuer())
                .issuedAt(Date.from(jetzt))
                .expiration(Date.from(jetzt.plus(einstellungen.validFor())))
                .signWith(schluessel)
                .compact();
    }

    /**
     * Prueft Signatur, Aussteller und Ablaufzeit.
     *
     * @throws JwtException wenn das Token nicht gueltig ist
     */
    public Claims readClaims(String token) {
        return Jwts.parser()
                .verifyWith(schluessel)
                .requireIssuer(einstellungen.issuer())
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    /** Liest die Rollen aus dem Token. */
    @SuppressWarnings("unchecked")
    public List<String> readRoles(Claims claims) {
        Object rollen = claims.get(ROLLEN_CLAIM);
        return rollen instanceof List<?> liste ? (List<String>) liste : List.of();
    }

    /** Gueltigkeitsdauer in Sekunden, damit der Client weiss, wann er sich neu anmelden muss. */
    public long validForSeconds() {
        return einstellungen.validFor().toSeconds();
    }
}
