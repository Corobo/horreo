package io.github.corobo.shop.inventory.infrastructure.adapter.in.api;

import io.github.corobo.shop.inventory.Inventory;
import io.github.corobo.shop.inventory.application.port.in.ReserveStockUseCase;
import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * Serves the module's public API by calling its inbound ports.
 */
@Component
class InventoryFacade implements Inventory {

    private final ReserveStockUseCase reserveStock;

    InventoryFacade(ReserveStockUseCase reserveStock) {
        this.reserveStock = reserveStock;
    }

    @Override
    public boolean reserve(Map<String, Integer> quantitiesBySku) {
        return reserveStock.reserve(quantitiesBySku);
    }
}
