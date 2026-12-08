package ch.clip.shop.cart;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI cartServiceOpenApi() {
        return new OpenAPI().info(new Info()
                .title("cart-service")
                .version("v1")
                .description("Warenkorb des Shops. Von aussen nur ueber das API-Gateway erreichbar; "
                        + "das Gateway laesst nur den eigenen Warenkorb zu."));
    }
}
