package io.github.corobo.shop.checkout.infrastructure.adapter.out.messaging;

import io.github.corobo.shop.checkout.domain.ReserveStock;
import java.util.List;
import java.util.UUID;

/**
 * Payload of {@code io.github.corobo.shop.inventory.reserve-stock.v1}.
 */
record ReserveStockV1(UUID checkoutId, List<Line> lines) {

    record Line(UUID productId, int quantity) {
    }

    static ReserveStockV1 from(ReserveStock command) {
        return new ReserveStockV1(command.checkoutId().value(),
                command.lines().stream().map(line -> new Line(line.productId(), line.quantity())).toList());
    }
}
