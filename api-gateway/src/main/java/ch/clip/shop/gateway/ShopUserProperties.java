package ch.clip.shop.gateway;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Die Benutzerinnen und Benutzer des Shops.
 *
 * <p>Fuer diese Schularbeit stehen sie in der application.yml, und zwar nur als
 * BCrypt-Hash. Im Quelltext steht kein Passwort. In einem echten Shop kaeme die
 * Liste aus einem Kundenservice oder einem Identity Provider.</p>
 */
@ConfigurationProperties(prefix = "app")
public record ShopUserProperties(List<ShopUser> users) {

    public record ShopUser(String username, String passwordHash, List<String> roles) {
    }
}
