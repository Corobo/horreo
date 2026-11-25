package io.github.corobo.shop.orders.infrastructure.adapter.out.inventory;

import io.github.corobo.shop.inventory.Inventory;
import io.github.corobo.shop.orders.application.port.out.StockReservations;
import io.github.corobo.shop.orders.domain.Order;
import io.github.corobo.shop.orders.domain.OrderLine;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/**
 * Reserves stock through the public API of the inventory module.
 */
@Component
class InventoryStockReservations implements StockReservations {

    private final Inventory inventory;

    InventoryStockReservations(Inventory inventory) {
        this.inventory = inventory;
    }

    @Override
    public boolean reserveFor(Order order) {
        var quantities = order.lines().stream().collect(Collectors.toMap(OrderLine::sku, OrderLine::quantity));
        return inventory.reserve(quantities);
    }
}
