package io.github.corobo.shop.orders.infrastructure.adapter.out.messaging;

import io.github.corobo.shop.orders.domain.OrderPlaced;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Payload of {@code io.github.corobo.shop.orders.order-placed.v1}.
 */
record OrderPlacedV1(UUID orderId, UUID customerId, long totalCents, Instant placedAt, List<Line> lines) {

    record Line(String sku, int quantity, long unitPriceCents) {
    }

    static OrderPlacedV1 from(OrderPlaced event) {
        return new OrderPlacedV1(event.orderId().value(), event.customerId().value(), event.totalCents(),
                event.occurredAt(), event.lines().stream()
                        .map(line -> new Line(line.sku(), line.quantity(), line.unitPriceCents()))
                        .toList());
    }
}
