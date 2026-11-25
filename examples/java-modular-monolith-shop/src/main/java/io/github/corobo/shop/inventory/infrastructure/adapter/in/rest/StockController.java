package io.github.corobo.shop.inventory.infrastructure.adapter.in.rest;

import io.github.corobo.shop.inventory.application.port.in.CountStockUseCase;
import io.github.corobo.shop.inventory.application.port.in.GetStockUseCase;
import io.github.corobo.shop.inventory.domain.StockItem;
import io.github.corobo.shop.inventory.infrastructure.adapter.in.rest.api.StockApi;
import io.github.corobo.shop.inventory.infrastructure.adapter.in.rest.model.StockCountRequest;
import io.github.corobo.shop.inventory.infrastructure.adapter.in.rest.model.StockResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RestController;

/**
 * HTTP endpoints for stock, implementing the interface generated from the module's OpenAPI contract.
 */
@RestController
class StockController implements StockApi {

    private final CountStockUseCase countStock;
    private final GetStockUseCase getStock;

    StockController(CountStockUseCase countStock, GetStockUseCase getStock) {
        this.countStock = countStock;
        this.getStock = getStock;
    }

    @Override
    @PreAuthorize("hasRole('inventory-manager')")
    public ResponseEntity<StockResponse> countStock(String sku, StockCountRequest request) {
        countStock.count(sku, request.onHand());
        return getStock(sku);
    }

    @Override
    public ResponseEntity<StockResponse> getStock(String sku) {
        return ResponseEntity.ok(toResponse(getStock.get(sku)));
    }

    private static StockResponse toResponse(StockItem item) {
        return new StockResponse(item.sku(), item.onHand(), item.reserved(), item.available());
    }
}
