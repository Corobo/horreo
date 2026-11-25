package io.github.corobo.shop.inventory.application.port.in;

import java.util.Map;

/**
 * Reserves stock for an order, all or nothing.
 */
public interface ReserveStockUseCase {

    boolean reserve(Map<String, Integer> quantitiesBySku);
}
