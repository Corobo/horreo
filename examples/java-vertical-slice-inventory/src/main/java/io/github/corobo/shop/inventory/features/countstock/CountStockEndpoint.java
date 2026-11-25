package io.github.corobo.shop.inventory.features.countstock;

import io.github.corobo.shop.inventory.shared.api.CountStockApi;
import io.github.corobo.shop.inventory.shared.api.model.StockCountRequest;
import io.github.corobo.shop.inventory.shared.api.model.StockResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

@RestController
class CountStockEndpoint implements CountStockApi {

    private final CountStockHandler handler;

    CountStockEndpoint(CountStockHandler handler) {
        this.handler = handler;
    }

    @Override
    public ResponseEntity<StockResponse> countStock(String sku, StockCountRequest request) {
        var stock = handler.count(sku, request.onHand());
        return ResponseEntity.ok(new StockResponse(stock.sku(), stock.onHand(), stock.reserved(), stock.available()));
    }
}
