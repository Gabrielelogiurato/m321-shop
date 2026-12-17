package ch.clip.shop.product;

import java.math.BigDecimal;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * Legt beim ersten Start ein paar Produkte an, damit der Shop nicht leer ist.
 *
 * <p>Nur ausserhalb der Tests aktiv: Im Test sollen die Daten aus dem Test
 * selbst kommen, sonst weiss man nie, was schon da war.</p>
 */
@Component
@Profile("!test")
public class DemoDataLoader implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoDataLoader.class);

    private final ProductRepository repository;

    public DemoDataLoader(ProductRepository repository) {
        this.repository = repository;
    }

    @Override
    public void run(String... args) {
        if (repository.count() > 0) {
            return;
        }
        repository.saveAll(List.of(
                new Product("Kabel", "USB-C auf USB-C, 1 m", new BigDecimal("12.90")),
                new Product("Adapter", "USB-C auf HDMI", new BigDecimal("24.00")),
                new Product("Maus", "Kabellos, zwei Tasten", new BigDecimal("19.50"))));
        log.info("Demodaten angelegt: {} Produkte", repository.count());
    }
}
