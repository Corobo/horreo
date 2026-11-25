package io.github.corobo.shop.orders.domain;

import java.time.Instant;
import java.util.List;

/**
 * An order was placed and waits for payment.
 */
public record OrderPlaced(OrderId orderId, CustomerId customerId, List<OrderLine> lines, long totalCents,
        Instant occurredAt) implements OrderEvent {

    public OrderPlaced {
        lines = List.copyOf(lines);
    }
}
