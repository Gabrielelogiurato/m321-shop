package ch.clip.shop.inventory;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Beschriftung der Swagger-Oberfläche unter /swagger-ui.html */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI lagerApi() {
        return new OpenAPI().info(new Info()
                .title("inventory-service")
                .version("0.0.1")
                .description("Lagerbestand und Reservierungen. Modul 321, Aufgabe 12."));
    }
}
