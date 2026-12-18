package ch.clip.shop.inventory;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StockRepository extends JpaRepository<Stock, Long> {

    List<Stock> findAllByOrderByProductIdAsc();
}
