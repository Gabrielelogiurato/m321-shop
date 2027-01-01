package ch.clip.shop.gateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

/**
 * Der einzige Einstieg von aussen.
 *
 * <p>Das Gateway hat keine eigene Fachlogik und keine Datenbank. Es nimmt
 * Anfragen entgegen, sucht über Eureka den passenden Service und leitet
 * weiter. In Woche 15 kommt hier die Anmeldung dazu.</p>
 *
 * <p>Die Routen stehen in {@code application.yml} und nicht im Code: Sie
 * ändern sich öfter als die Logik, und in der Konfiguration sind sie auf
 * einen Blick lesbar.</p>
 *
 * <p>Seit Woche 15 prüft das Gateway auch die Anmeldung. Die Services
 * dahinter prüfen kein Token — sie verlassen sich auf die Kopfzeile
 * {@code X-User-Id}, die nur das Gateway setzen kann.</p>
 */
@SpringBootApplication
@EnableConfigurationProperties({JwtProperties.class, ShopUserProperties.class})
public class ApiGatewayApplication {

    public static void main(String[] args) {
        SpringApplication.run(ApiGatewayApplication.class, args);
    }
}
