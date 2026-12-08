package ch.clip.shop.gateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

/**
 * Einstiegspunkt des Shops. Das Gateway macht zwei Dinge:
 * es verteilt die Anfragen auf die Services und es prueft die Anmeldung.
 */
@SpringBootApplication
@EnableConfigurationProperties({ShopUserProperties.class, JwtProperties.class})
public class ApiGatewayApplication {

    public static void main(String[] args) {
        SpringApplication.run(ApiGatewayApplication.class, args);
    }
}
