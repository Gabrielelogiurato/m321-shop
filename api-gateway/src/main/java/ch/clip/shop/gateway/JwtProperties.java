package ch.clip.shop.gateway;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Einstellungen des Tokens.
 *
 * @param secret     Schluessel zum Signieren. Kommt aus der Umgebungsvariablen
 *                   JWT_SECRET. Bleibt er leer, erzeugt {@link JwtService} fuer
 *                   diesen Start einen zufaelligen Schluessel. So steht nirgends
 *                   ein fest eingebautes Geheimnis im Quelltext.
 * @param validFor   Wie lange ein Token gilt.
 * @param issuer     Wer das Token ausgestellt hat.
 */
@ConfigurationProperties(prefix = "app.jwt")
public record JwtProperties(String secret, Duration validFor, String issuer) {

    public JwtProperties {
        if (validFor == null) {
            validFor = Duration.ofHours(1);
        }
        if (issuer == null || issuer.isBlank()) {
            issuer = "shop-api-gateway";
        }
    }
}
