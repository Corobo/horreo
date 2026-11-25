package io.github.corobo.shop.inventory.features.getstock;

import io.github.corobo.shop.inventory.shared.stock.StockItemNotFoundException;
import io.github.corobo.shop.inventory.shared.stock.StockItemRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
class GetStockHandler {

    private final StockItemRepository items;

    GetStockHandler(StockItemRepository items) {
        this.items = items;
    }

    @Transactional(readOnly = true)
    StockLevel get(String sku) {
        return items.findById(sku)
                .map(item -> new StockLevel(item.getSku(), item.getOnHand(), item.getReserved(), item.getAvailable()))
                .orElseThrow(() -> new StockItemNotFoundException(sku));
    }
}
