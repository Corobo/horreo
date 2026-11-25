package io.github.corobo.shop.orders.application.port.in.query;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Read model of an order.
 */
public record OrderView(UUID id, UUID customerId, String status, long totalCents, Instant placedAt,
        List<Line> lines) {

    public OrderView {
        lines = List.copyOf(lines);
    }

    /**
     * One line of the order.
     */
    public record Line(String sku, int quantity, long unitPriceCents) {
    }
}
