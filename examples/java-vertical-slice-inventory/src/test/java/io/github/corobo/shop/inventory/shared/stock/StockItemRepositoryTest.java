package io.github.corobo.shop.inventory.shared.stock;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.corobo.shop.inventory.TestcontainersConfiguration;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;

@DataJpaTest
@Import(TestcontainersConfiguration.class)
class StockItemRepositoryTest {

    @Autowired
    StockItemRepository items;

    @Autowired
    TestEntityManager entityManager;

    @Test
    void storesAndLoadsAStockItem() {
        var item = new StockItem("MUG-" + UUID.randomUUID());
        item.count(5);
        item.reserve(2);
        items.saveAndFlush(item);
        entityManager.clear();

        assertThat(items.findById(item.getSku())).get().satisfies(loaded -> {
            assertThat(loaded.getOnHand()).isEqualTo(5);
            assertThat(loaded.getReserved()).isEqualTo(2);
            assertThat(loaded.getAvailable()).isEqualTo(3);
        });
    }
}
