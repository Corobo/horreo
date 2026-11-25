package io.github.corobo.shop.inventory.application.usecase;

import io.github.corobo.shop.inventory.application.port.in.CountStockUseCase;
import io.github.corobo.shop.inventory.application.port.out.StockRepository;
import io.github.corobo.shop.inventory.domain.StockItem;

public class CountStockService implements CountStockUseCase {

    private final StockRepository stock;

    public CountStockService(StockRepository stock) {
        this.stock = stock;
    }

    @Override
    public void count(String sku, int unitsOnHand) {
        var item = stock.findBySku(sku).orElseGet(() -> StockItem.empty(sku));
        item.count(unitsOnHand);
        stock.save(item);
    }
}
