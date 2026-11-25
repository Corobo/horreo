package io.github.corobo.shop.inventory.application.port.out;

import io.github.corobo.shop.inventory.domain.StockItem;
import java.util.Optional;

public interface StockRepository {

    Optional<StockItem> findBySku(String sku);

    void save(StockItem item);
}
