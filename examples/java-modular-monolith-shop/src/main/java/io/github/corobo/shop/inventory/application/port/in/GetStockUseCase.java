package io.github.corobo.shop.inventory.application.port.in;

import io.github.corobo.shop.inventory.domain.StockItem;

public interface GetStockUseCase {

    StockItem get(String sku);
}
