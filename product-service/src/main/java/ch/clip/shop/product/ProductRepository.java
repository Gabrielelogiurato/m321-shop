package ch.clip.shop.product;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProductRepository extends JpaRepository<Product, Long> {

    /** Fuer die Pruefung auf doppelte Namen, unabhaengig von Gross- und Kleinschreibung. */
    Optional<Product> findByNameIgnoreCase(String name);

    List<Product> findAllByOrderByNameAsc();
}
