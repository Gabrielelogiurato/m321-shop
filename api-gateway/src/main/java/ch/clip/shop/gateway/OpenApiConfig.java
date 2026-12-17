package ch.clip.shop.gateway;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Beschriftung der Swagger-Oberfläche des Gateways.
 *
 * <p>Das Gateway hat selbst kaum Endpunkte. Jeder Service bringt seine
 * eigene Swagger-Seite mit; diese hier beschreibt nur den Einstieg.</p>
 */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI gatewayApi() {
        return new OpenAPI().info(new Info()
                .title("api-gateway")
                .version("0.0.1")
                .description("Einstiegspunkt des Shops. Leitet an die Services weiter. "
                        + "Modul 321, Aufgabe 12."));
    }
}
