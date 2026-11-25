package io.github.corobo.shop.inventory.application;

import io.github.corobo.shop.inventory.application.port.out.StockRepository;
import io.github.corobo.shop.inventory.domain.StockItem;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

public class InMemoryStockRepository implements StockRepository {

    private final Map<String, StockItem> items = new HashMap<>();

    @Override
    public Optional<StockItem> findBySku(String sku) {
        return Optional.ofNullable(items.get(sku))
                .map(item -> StockItem.restore(item.sku(), item.onHand(), item.reserved()));
    }

    @Override
    public void save(StockItem item) {
        items.put(item.sku(), StockItem.restore(item.sku(), item.onHand(), item.reserved()));
    }
}
