package io.github.corobo.shop.inventory.features.getstock;

import io.github.corobo.shop.inventory.shared.api.GetStockApi;
import io.github.corobo.shop.inventory.shared.api.model.StockResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

@RestController
class GetStockEndpoint implements GetStockApi {

    private final GetStockHandler handler;

    GetStockEndpoint(GetStockHandler handler) {
        this.handler = handler;
    }

    @Override
    public ResponseEntity<StockResponse> getStock(String sku) {
        var stock = handler.get(sku);
        return ResponseEntity.ok(new StockResponse(stock.sku(), stock.onHand(), stock.reserved(), stock.available()));
    }
}
