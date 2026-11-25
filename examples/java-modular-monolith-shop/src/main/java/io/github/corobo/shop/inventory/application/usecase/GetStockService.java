package io.github.corobo.shop.inventory.application.usecase;

import io.github.corobo.shop.inventory.application.port.in.GetStockUseCase;
import io.github.corobo.shop.inventory.application.port.out.StockRepository;
import io.github.corobo.shop.inventory.domain.StockItem;
import io.github.corobo.shop.inventory.domain.StockItemNotFoundException;

public class GetStockService implements GetStockUseCase {

    private final StockRepository stock;

    public GetStockService(StockRepository stock) {
        this.stock = stock;
    }

    @Override
    public StockItem get(String sku) {
        return stock.findBySku(sku).orElseThrow(() -> new StockItemNotFoundException(sku));
    }
}
