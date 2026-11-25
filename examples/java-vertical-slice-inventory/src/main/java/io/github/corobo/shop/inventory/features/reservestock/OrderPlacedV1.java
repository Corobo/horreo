package io.github.corobo.shop.inventory.features.reservestock;

import java.util.List;
import java.util.UUID;

/**
 * What this feature reads from the payload of {@code io.github.corobo.shop.orders.order-placed.v1}.
 */
record OrderPlacedV1(UUID orderId, List<Line> lines) {

    record Line(String sku, int quantity) {
    }
}
