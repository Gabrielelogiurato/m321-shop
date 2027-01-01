package ch.clip.shop.gateway;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Einstellungen rund um das Token.
 *
 * @param secret   Signaturschlüssel. Kommt aus der Umgebungsvariablen
 *                 JWT_SECRET. Bleibt er leer, erzeugt der Dienst beim Start
 *                 einen zufälligen Schlüssel — so steht nie ein Geheimnis
 *                 im Quelltext.
 * @param validFor wie lange ein Token gilt
 * @param issuer   wer das Token ausgestellt hat
 */
@ConfigurationProperties(prefix = "app.jwt")
public record JwtProperties(String secret, Duration validFor, String issuer) {
}
