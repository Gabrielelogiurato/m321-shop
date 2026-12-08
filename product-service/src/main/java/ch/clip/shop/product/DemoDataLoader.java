package ch.clip.shop.product;

import java.math.BigDecimal;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * Legt beim ersten Start ein paar Produkte an, damit der Shop sofort etwas anzeigt.
 * Im Testprofil abgeschaltet, damit die Tests mit einer leeren Datenbank starten.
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
                new Product("USB-C Kabel", "1 Meter, 60 Watt", new BigDecimal("12.90")),
                new Product("HDMI Adapter", "USB-C auf HDMI", new BigDecimal("24.50")),
                new Product("Taschenrechner", "TI-30 fuer die Pruefung", new BigDecimal("18.00")),
                new Product("Notizbuch", "A5, kariert", new BigDecimal("6.80"))));
        log.info("Vier Demo-Produkte angelegt.");
    }
}
