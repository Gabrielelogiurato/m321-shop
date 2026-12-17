package ch.clip.shop.product;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Fachlogik des Katalogs: anlegen, lesen, aendern, loeschen.
 *
 * <p>Die Pruefungen stehen hier und nicht im Controller. So gelten sie auch
 * dann, wenn der Service spaeter von woanders aufgerufen wird, und sie lassen
 * sich ohne HTTP testen.</p>
 */
@Service
@Transactional
public class ProductService {

    /** Kleinster erlaubter Preis. Ein Gratisprodukt ist fachlich kein Produkt. */
    private static final BigDecimal KLEINSTER_PREIS = new BigDecimal("0.01");

    private final ProductRepository repository;

    public ProductService(ProductRepository repository) {
        this.repository = repository;
    }

    public ProductResponse create(ProductRequest anfrage) {
        String name = pruefeName(anfrage.name());
        pruefePreis(anfrage.price());
        pruefeNameIstFrei(name, null);

        Product neu = new Product(name, anfrage.description(), anfrage.price());
        return ProductResponse.von(repository.save(neu));
    }

    @Transactional(readOnly = true)
    public List<ProductResponse> findAll() {
        return repository.findAllByOrderByNameAsc().stream()
                .map(ProductResponse::von)
                .toList();
    }

    @Transactional(readOnly = true)
    public ProductResponse findById(Long id) {
        return ProductResponse.von(ladeProdukt(id));
    }

    public ProductResponse update(Long id, ProductRequest anfrage) {
        String name = pruefeName(anfrage.name());
        pruefePreis(anfrage.price());

        Product vorhanden = ladeProdukt(id);
        pruefeNameIstFrei(name, vorhanden);

        vorhanden.aktualisiere(name, anfrage.description(), anfrage.price());
        return ProductResponse.von(repository.save(vorhanden));
    }

    public void delete(Long id) {
        if (!repository.existsById(id)) {
            throw new ProductNotFoundException(id);
        }
        repository.deleteById(id);
    }

    private Product ladeProdukt(Long id) {
        return repository.findById(id).orElseThrow(() -> new ProductNotFoundException(id));
    }

    /** Leerzeichen am Rand entfernen, damit " Kabel" und "Kabel" dasselbe sind. */
    private String pruefeName(String name) {
        if (name == null || name.isBlank()) {
            throw new InvalidProductException("Der Name darf nicht leer sein.");
        }
        return name.trim();
    }

    private void pruefePreis(BigDecimal preis) {
        if (preis == null) {
            throw new InvalidProductException("Der Preis fehlt.");
        }
        if (preis.compareTo(KLEINSTER_PREIS) < 0) {
            throw new InvalidProductException(
                    "Der Preis muss mindestens " + KLEINSTER_PREIS + " betragen.");
        }
    }

    /**
     * Der Name muss eindeutig sein. Beim Aendern darf ein Produkt aber seinen
     * eigenen Namen behalten — sonst koennte man nur noch den Preis anpassen,
     * indem man das Produkt umbenennt.
     */
    private void pruefeNameIstFrei(String name, Product eigenes) {
        Optional<Product> gleichnamig = repository.findByNameIgnoreCase(name);
        if (gleichnamig.isPresent() && gleichnamig.get() != eigenes) {
            throw new InvalidProductException("Ein Produkt mit dem Namen \"" + name
                    + "\" gibt es schon.");
        }
    }
}
