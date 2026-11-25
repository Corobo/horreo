package io.github.corobo.shop.inventory.application.usecase;

import io.github.corobo.shop.inventory.application.port.in.ReserveStockUseCase;
import io.github.corobo.shop.inventory.application.port.out.StockRepository;
import io.github.corobo.shop.inventory.domain.StockItem;
import java.util.ArrayList;
import java.util.Map;

public class ReserveStockService implements ReserveStockUseCase {

    private final StockRepository stock;

    public ReserveStockService(StockRepository stock) {
        this.stock = stock;
    }

    @Override
    public boolean reserve(Map<String, Integer> quantitiesBySku) {
        var items = new ArrayList<StockItem>();
        for (var entry : quantitiesBySku.entrySet()) {
            var item = stock.findBySku(entry.getKey());
            if (item.isEmpty() || !item.get().canReserve(entry.getValue())) {
                return false;
            }
            item.get().reserve(entry.getValue());
            items.add(item.get());
        }
        items.forEach(stock::save);
        return true;
    }
}
