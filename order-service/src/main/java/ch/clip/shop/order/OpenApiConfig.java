package ch.clip.shop.order;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Beschriftung der Swagger-Oberfläche unter /swagger-ui.html */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI bestellungApi() {
        return new OpenAPI().info(new Info()
                .title("order-service")
                .version("0.0.1")
                .description("Bestellungen des Shops. Modul 321, Aufgabe 12."));
    }
}
