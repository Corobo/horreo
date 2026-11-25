package io.github.corobo.shop.inventory.features.countstock;

import io.github.corobo.shop.inventory.shared.stock.StockItem;
import io.github.corobo.shop.inventory.shared.stock.StockItemRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Records the result of counting the units of a SKU on hand. The first count starts tracking the SKU.
 */
@Component
class CountStockHandler {

    private final StockItemRepository items;

    CountStockHandler(StockItemRepository items) {
        this.items = items;
    }

    @Transactional
    CountedStock count(String sku, int unitsOnHand) {
        var item = items.findById(sku).orElseGet(() -> new StockItem(sku));
        item.count(unitsOnHand);
        items.save(item);
        return new CountedStock(item.getSku(), item.getOnHand(), item.getReserved(), item.getAvailable());
    }
}
