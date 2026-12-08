package ch.clip.shop.cart;

import feign.FeignException;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Kapselt den Aufruf des product-service und sichert ihn mit einem Circuit Breaker ab.
 *
 * <p>Zwei Faelle werden bewusst unterschieden:</p>
 * <ul>
 *   <li>404 vom Katalog ist eine fachliche Antwort ("Produkt gibt es nicht") und
 *       zaehlt nicht als Fehler des Circuit Breakers. Dafuer sorgt
 *       ignoreExceptions in der application.yml.</li>
 *   <li>Alles andere (keine Verbindung, 500, zu langsam) ist ein Ausfall. Nach
 *       genuegend solchen Aufrufen oeffnet der Kreis und der Fallback antwortet
 *       sofort, ohne den product-service noch einmal zu belasten.</li>
 * </ul>
 */
@Component
public class ProductCatalog {

    private static final Logger log = LoggerFactory.getLogger(ProductCatalog.class);

    private final ProductClient client;

    public ProductCatalog(ProductClient client) {
        this.client = client;
    }

    @CircuitBreaker(name = "product-service-cb", fallbackMethod = "katalogNichtErreichbar")
    public ProductResponse findById(Long productId) {
        return client.findById(productId);
    }

    /** Fallback fuer den fachlichen Fall: Der Katalog kennt die Id nicht. */
    @SuppressWarnings("unused")
    private ProductResponse katalogNichtErreichbar(Long productId, FeignException.NotFound ausnahme) {
        throw new ProductNotFoundException(productId);
    }

    /** Fallback fuer den Ausfall: Der Katalog antwortet nicht oder zu spaet. */
    @SuppressWarnings("unused")
    private ProductResponse katalogNichtErreichbar(Long productId, Throwable ursache) {
        log.warn("product-service nicht erreichbar bei Produkt {}: {}", productId, ursache.toString());
        throw new ProductCatalogUnavailableException(ursache);
    }
}
