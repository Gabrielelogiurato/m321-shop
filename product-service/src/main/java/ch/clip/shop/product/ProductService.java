package ch.clip.shop.product;

import java.math.BigDecimal;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Fachlogik des Produktkatalogs.
 *
 * <p>Die drei Regeln: Der Name darf nicht leer sein, der Preis muss groesser
 * als 0 sein und ein Name darf nur einmal vorkommen.</p>
 */
@Service
@Transactional
public class ProductService {

    private final ProductRepository repository;

    public ProductService(ProductRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public List<ProductResponse> findAll() {
        return repository.findAll().stream()
                .map(ProductResponse::von)
                .toList();
    }

    @Transactional(readOnly = true)
    public ProductResponse findById(Long id) {
        return ProductResponse.von(ladeProdukt(id));
    }

    public ProductResponse create(ProductRequest request) {
        String name = pruefeName(request.name());
        pruefePreis(request.price());
        pruefeNameNochNichtVergeben(name);

        Product produkt = new Product(name, request.description(), request.price());
        return ProductResponse.von(repository.save(produkt));
    }

    public ProductResponse update(Long id, ProductRequest request) {
        Product produkt = ladeProdukt(id);
        String name = pruefeName(request.name());
        pruefePreis(request.price());
        // Nur pruefen, wenn der Name wirklich wechselt: sonst meldet das Produkt sich selbst als Konflikt.
        if (!produkt.getName().equalsIgnoreCase(name)) {
            pruefeNameNochNichtVergeben(name);
        }

        produkt.update(name, request.description(), request.price());
        return ProductResponse.von(repository.save(produkt));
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

    private String pruefeName(String name) {
        if (name == null || name.isBlank()) {
            throw new InvalidProductException("Der Name darf nicht leer sein.");
        }
        return name.trim();
    }

    private void pruefePreis(BigDecimal preis) {
        if (preis == null || preis.compareTo(BigDecimal.ZERO) <= 0) {
            throw new InvalidProductException("Der Preis muss groesser als 0 sein.");
        }
    }

    private void pruefeNameNochNichtVergeben(String name) {
        if (repository.findByNameIgnoreCase(name).isPresent()) {
            throw new InvalidProductException("Ein Produkt mit dem Namen " + name + " ist bereits vorhanden.");
        }
    }
}
