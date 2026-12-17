package ch.clip.shop.product;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Beschriftung der Swagger-Oberflaeche unter /swagger-ui.html */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI produktApi() {
        return new OpenAPI().info(new Info()
                .title("product-service")
                .version("0.0.1")
                .description("Produktkatalog des Shops. Modul 321, Aufgabe 12."));
    }
}
