package ch.clip.shop.gateway;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.util.Collection;
import java.util.Date;
import java.util.List;
import java.util.Optional;
import javax.crypto.SecretKey;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Stellt Tokens aus und prüft sie.
 *
 * <p>Ein Token ist eine signierte Behauptung: «Diese Person heisst anna und
 * hat die Rolle CUSTOMER.» Wer den Schlüssel nicht kennt, kann die
 * Behauptung nicht fälschen — aber lesen kann sie jeder. Darum stehen im
 * Token keine Geheimnisse, nur Benutzername und Rollen.</p>
 *
 * <p>Die {@link Clock} kommt von aussen, damit sich im Test ein abgelaufenes
 * Token prüfen lässt, ohne tatsächlich zu warten.</p>
 */
public class JwtService {

    private static final Logger log = LoggerFactory.getLogger(JwtService.class);

    /** Name des Feldes im Token, in dem die Rollen stehen. */
    private static final String ROLLEN = "roles";

    private final JwtProperties einstellungen;
    private final Clock uhr;
    private final SecretKey schluessel;

    public JwtService(JwtProperties einstellungen, Clock uhr) {
        this.einstellungen = einstellungen;
        this.uhr = uhr;
        this.schluessel = baueSchluessel(einstellungen.secret());
    }

    /**
     * Ohne gesetzten Schlüssel entsteht ein zufälliger.
     *
     * <p>Absicht: So gibt es keinen eingebauten Standardschlüssel, den jemand
     * aus dem öffentlichen Repository ablesen könnte. Der Preis ist, dass
     * Tokens beim Neustart ungültig werden und bei mehreren Instanzen nicht
     * zusammenpassen — für den Betrieb gehört deshalb JWT_SECRET gesetzt.</p>
     */
    private SecretKey baueSchluessel(String geheimnis) {
        if (geheimnis == null || geheimnis.isBlank()) {
            log.warn("JWT_SECRET ist nicht gesetzt. Es wird ein zufälliger Schlüssel "
                    + "erzeugt; Tokens gelten nur, solange dieser Dienst läuft.");
            return Jwts.SIG.HS256.key().build();
        }
        return Keys.hmacShaKeyFor(geheimnis.getBytes(StandardCharsets.UTF_8));
    }

    public String stelleAus(String benutzername, Collection<String> rollen) {
        Instant jetzt = uhr.instant();
        return Jwts.builder()
                .subject(benutzername)
                .claim(ROLLEN, List.copyOf(rollen))
                .issuer(einstellungen.issuer())
                .issuedAt(Date.from(jetzt))
                .expiration(Date.from(jetzt.plus(einstellungen.validFor())))
                // Algorithmus ausdrücklich festlegen. Ohne Angabe wählt jjwt
                // ihn nach Schlüssellänge — dann signiert ein langer
                // Schlüssel plötzlich mit HS384 statt HS256, und die
                // Dokumentation stimmt nicht mehr mit dem Code überein.
                .signWith(schluessel, Jwts.SIG.HS256)
                .compact();
    }

    /**
     * Prüft Signatur, Aussteller und Ablauf.
     *
     * <p>Gibt bewusst ein {@link Optional} zurück statt eine Ausnahme zu
     * werfen: Ein ungültiges Token ist der Normalfall, nicht die Ausnahme —
     * abgelaufen, falsch abgetippt, von gestern. Der Aufrufer soll das
     * behandeln, ohne überall try/catch zu schreiben.</p>
     */
    public Optional<GeprueftesToken> pruefe(String token) {
        if (token == null || token.isBlank()) {
            return Optional.empty();
        }
        try {
            Claims inhalt = Jwts.parser()
                    .verifyWith(schluessel)
                    .requireIssuer(einstellungen.issuer())
                    .clock(() -> Date.from(uhr.instant()))
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();

            return Optional.of(new GeprueftesToken(inhalt.getSubject(), leseRollen(inhalt)));
        } catch (JwtException | IllegalArgumentException fehler) {
            // Signatur falsch, abgelaufen, fremder Aussteller oder gar kein
            // Token. Für den Aufrufer macht das keinen Unterschied: ungültig.
            log.debug("Token abgelehnt: {}", fehler.getMessage());
            return Optional.empty();
        }
    }

    private List<String> leseRollen(Claims inhalt) {
        Object rollen = inhalt.get(ROLLEN);
        if (rollen instanceof Collection<?> liste) {
            return liste.stream().map(String::valueOf).toList();
        }
        return List.of();
    }
}
