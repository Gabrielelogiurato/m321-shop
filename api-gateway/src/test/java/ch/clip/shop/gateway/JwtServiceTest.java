package ch.clip.shop.gateway;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Unit-Tests des Tokens: ausstellen, lesen und alle Faelle, in denen ein Token
 * abgelehnt werden muss.
 */
class JwtServiceTest {

    private static final String GEHEIMNIS = "ein-geheimnis-mit-mindestens-32-zeichen";
    private static final String ANDERES_GEHEIMNIS = "ein-anderes-geheimnis-mit-32-zeichen!!";

    private JwtService service(String geheimnis, Duration gueltigkeit) {
        return new JwtService(new JwtProperties(geheimnis, gueltigkeit, "shop-api-gateway"));
    }

    @Test
    @DisplayName("Ein ausgestelltes Token enthaelt Benutzername und Rollen")
    void stelltTokenMitBenutzerUndRollenAus() {
        JwtService service = service(GEHEIMNIS, Duration.ofHours(1));

        String token = service.createToken("anna", List.of("CUSTOMER"));
        Claims claims = service.readClaims(token);

        assertThat(claims.getSubject()).isEqualTo("anna");
        assertThat(service.readRoles(claims)).containsExactly("CUSTOMER");
        assertThat(claims.getIssuer()).isEqualTo("shop-api-gateway");
        assertThat(claims.getExpiration()).isAfter(claims.getIssuedAt());
    }

    @Test
    @DisplayName("Mehrere Rollen bleiben erhalten")
    void behaeltMehrereRollen() {
        JwtService service = service(GEHEIMNIS, Duration.ofHours(1));

        Claims claims = service.readClaims(service.createToken("admin", List.of("CUSTOMER", "ADMIN")));

        assertThat(service.readRoles(claims)).containsExactly("CUSTOMER", "ADMIN");
    }

    @Test
    @DisplayName("Ein Token mit fremder Signatur wird abgelehnt")
    void lehntFremdeSignaturAb() {
        String fremdesToken = service(ANDERES_GEHEIMNIS, Duration.ofHours(1))
                .createToken("anna", List.of("CUSTOMER"));
        JwtService service = service(GEHEIMNIS, Duration.ofHours(1));

        assertThatThrownBy(() -> service.readClaims(fremdesToken))
                .isInstanceOf(JwtException.class);
    }

    @Test
    @DisplayName("Ein abgelaufenes Token wird abgelehnt")
    void lehntAbgelaufenesTokenAb() {
        // Negative Gueltigkeit: Das Token laeuft eine Sekunde vor seiner Ausstellung ab.
        JwtService service = service(GEHEIMNIS, Duration.ofSeconds(-1));

        String token = service.createToken("anna", List.of("CUSTOMER"));

        assertThatThrownBy(() -> service.readClaims(token))
                .isInstanceOf(io.jsonwebtoken.ExpiredJwtException.class);
    }

    @Test
    @DisplayName("Ein Token eines anderen Ausstellers wird abgelehnt")
    void lehntFremdenAusstellerAb() {
        JwtService fremdesGateway =
                new JwtService(new JwtProperties(GEHEIMNIS, Duration.ofHours(1), "anderes-gateway"));
        String token = fremdesGateway.createToken("anna", List.of("CUSTOMER"));

        assertThatThrownBy(() -> service(GEHEIMNIS, Duration.ofHours(1)).readClaims(token))
                .isInstanceOf(JwtException.class);
    }

    @Test
    @DisplayName("Reiner Unsinn statt eines Tokens wird abgelehnt")
    void lehntUnsinnAb() {
        JwtService service = service(GEHEIMNIS, Duration.ofHours(1));

        assertThatThrownBy(() -> service.readClaims("das-ist-kein-token"))
                .isInstanceOfAny(JwtException.class, IllegalArgumentException.class);
    }

    @Test
    @DisplayName("Ein zu kurzes Geheimnis wird beim Start abgelehnt")
    void lehntZuKurzesGeheimnisAb() {
        assertThatThrownBy(() -> service("zu-kurz", Duration.ofHours(1)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("32");
    }

    @Test
    @DisplayName("Ohne gesetztes Geheimnis wird ein Zufallsschluessel erzeugt")
    void erzeugtZufallsschluesselOhneGeheimnis() {
        JwtService service = service("", Duration.ofHours(1));

        String token = service.createToken("anna", List.of("CUSTOMER"));

        assertThat(service.readClaims(token).getSubject()).isEqualTo("anna");
        // Ein zweiter Start hat einen anderen Schluessel: das Token gilt dort nicht.
        assertThatThrownBy(() -> service("", Duration.ofHours(1)).readClaims(token))
                .isInstanceOf(JwtException.class);
    }
}
