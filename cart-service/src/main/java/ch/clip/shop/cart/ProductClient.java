package ch.clip.shop.cart;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Zugriff auf den product-service.
 *
 * <p>Der Name {@code product-service} ist kein Hostname, sondern der Name,
 * unter dem sich der Service bei Eureka angemeldet hat. Feign fragt dort
 * nach der Adresse. Darum steht nirgends eine feste IP im Code.</p>
 */
@FeignClient(name = "product-service")
public interface ProductClient {

    @GetMapping("/products/{id}")
    ProductResponse findById(@PathVariable("id") Long id);
}
