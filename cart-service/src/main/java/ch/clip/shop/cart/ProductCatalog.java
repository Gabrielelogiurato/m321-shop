package ch.clip.shop.cart;

import feign.FeignException;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Kapselt den Aufruf des product-service und sichert ihn ab.
 *
 * <p>Der Circuit Breaker zaehlt die fehlgeschlagenen Aufrufe. Steigt die
 * Fehlerquote über die Schwelle, öffnet er den Kreis: Weitere Aufrufe gehen
 * gar nicht mehr hinaus, sondern landen sofort im Fallback. Das schützt zwei
 * Seiten — der Warenkorb wartet nicht mehr in jede Zeitüberschreitung hinein,
 * und der ohnehin kranke Katalog bekommt Ruhe.</p>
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
        try {
            return client.findById(productId);
        } catch (FeignException.NotFound fehler) {
            // Ein unbekanntes Produkt ist kein Ausfall des Katalogs, sondern
            // eine gültige Antwort. Darum hier übersetzen und nicht als
            // Fehler in die Statistik des Circuit Breakers einfliessen lassen.
            throw new ProductNotFoundException(productId);
        }
    }

    /**
     * Greift, wenn der Katalog nicht antwortet oder der Kreis offen ist.
     *
     * <p>Bewusst <b>kein</b> Ersatzpreis: Ein erfundener Preis würde eine
     * falsche Summe erzeugen, und die stünde später auf der Bestellung.
     * Lieber ein ehrlicher Fehler als eine falsche Zahl.</p>
     */
    @SuppressWarnings("unused")
    private ProductResponse katalogNichtErreichbar(Long productId, Throwable ursache) {
        if (ursache instanceof ProductNotFoundException nichtGefunden) {
            throw nichtGefunden;
        }
        log.warn("product-service nicht erreichbar bei Produkt {}: {}", productId,
                ursache.toString());
        throw new ProductCatalogUnavailableException(ursache);
    }
}
