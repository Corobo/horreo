package io.github.corobo.shop.inventory.infrastructure.adapter.out.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.corobo.shop.TestcontainersConfiguration;
import io.github.corobo.shop.inventory.application.port.out.StockRepository;
import io.github.corobo.shop.inventory.domain.StockItem;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;

@DataJpaTest
@Import({TestcontainersConfiguration.class, StockPersistenceAdapter.class})
class StockPersistenceAdapterTest {

    @Autowired
    StockRepository stock;

    @Autowired
    TestEntityManager entityManager;

    @Test
    void storesAndRestoresAStockItemAndItsChanges() {
        var sku = "MUG-" + UUID.randomUUID();
        var item = StockItem.empty(sku);
        item.count(5);
        stock.save(item);
        entityManager.flush();
        entityManager.clear();

        var loaded = stock.findBySku(sku).orElseThrow();
        loaded.reserve(2);
        stock.save(loaded);
        entityManager.flush();
        entityManager.clear();

        assertThat(stock.findBySku(sku)).get().usingRecursiveComparison()
                .isEqualTo(StockItem.restore(sku, 5, 2));
    }
}
