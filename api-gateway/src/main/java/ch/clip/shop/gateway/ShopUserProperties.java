package ch.clip.shop.gateway;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Die Benutzer des Shops, aus der Konfiguration gelesen.
 *
 * <p>Gespeichert ist nur der BCrypt-Hash, nie das Passwort selbst. Aus einem
 * Hash lässt sich das Passwort nicht zurückrechnen — selbst wer die
 * Konfiguration liest, kann sich damit nicht anmelden.</p>
 *
 * <p>Für diese Schularbeit stehen die Benutzer fest in der Konfiguration. In
 * einem echten Shop kämen sie aus einer Datenbank oder einem Identity
 * Provider.</p>
 */
@ConfigurationProperties(prefix = "app")
public record ShopUserProperties(List<ShopUser> users) {

    public record ShopUser(String username, String passwordHash, List<String> roles) {
    }
}
