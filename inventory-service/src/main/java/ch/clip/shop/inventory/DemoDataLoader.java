package ch.clip.shop.inventory;

import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * Legt beim ersten Start Bestände für die drei Demoprodukte an.
 *
 * <p>Nur ausserhalb der Tests aktiv: Im Test sollen die Daten aus dem Test
 * selbst kommen.</p>
 */
@Component
@Profile("!test")
public class DemoDataLoader implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoDataLoader.class);

    private final StockRepository repository;

    public DemoDataLoader(StockRepository repository) {
        this.repository = repository;
    }

    @Override
    public void run(String... args) {
        if (repository.count() > 0) {
            return;
        }
        repository.saveAll(List.of(
                new Stock(1L, 50),
                new Stock(2L, 30),
                new Stock(3L, 20)));
        log.info("Demobestände angelegt: {} Produkte", repository.count());
    }
}
