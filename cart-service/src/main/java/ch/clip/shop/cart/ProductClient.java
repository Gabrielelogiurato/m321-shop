package ch.clip.shop.cart;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Zugriff auf den product-service.
 *
 * <p>Ohne gesetzte URL sucht Feign den Service ueber Eureka unter dem Namen
 * product-service. Im Test wird die URL auf einen WireMock-Server gesetzt.</p>
 */
@FeignClient(name = "product-service", url = "${shop.product-service.url:}")
public interface ProductClient {

    @GetMapping("/products/{id}")
    ProductResponse findById(@PathVariable("id") Long id);
}
