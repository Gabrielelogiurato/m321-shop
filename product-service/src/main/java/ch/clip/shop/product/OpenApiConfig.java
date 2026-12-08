package ch.clip.shop.product;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI productServiceOpenApi() {
        return new OpenAPI().info(new Info()
                .title("product-service")
                .version("v1")
                .description("Produktkatalog des Shops. Aufrufe von aussen laufen ueber das API-Gateway "
                        + "und muessen fuer schreibende Zugriffe ein gueltiges JWT mitbringen."));
    }
}
