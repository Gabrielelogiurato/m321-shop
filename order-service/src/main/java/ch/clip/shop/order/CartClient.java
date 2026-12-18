package ch.clip.shop.order;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Zugriff auf den cart-service.
 *
 * <p>Das ist die einzige Stelle, an der mein Teil von Gabrieles Teil abhängt.
 * Der Name {@code cart-service} wird bei Eureka nachgeschlagen, darum steht
 * hier keine Adresse.</p>
 */
@FeignClient(name = "cart-service")
public interface CartClient {

    @GetMapping("/carts/{userId}")
    CartResponse findByUserId(@PathVariable("userId") String userId);

    @DeleteMapping("/carts/{userId}")
    void clear(@PathVariable("userId") String userId);
}
