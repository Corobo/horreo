package io.github.corobo.shop.orders.infrastructure.adapter.out.messaging;

import io.github.corobo.shop.orders.domain.OrderCancelled;
import java.time.Instant;
import java.util.UUID;

/**
 * Payload of {@code io.github.corobo.shop.orders.order-cancelled.v1}.
 */
record OrderCancelledV1(UUID orderId, String reason, Instant cancelledAt) {

    static OrderCancelledV1 from(OrderCancelled event) {
        return new OrderCancelledV1(event.orderId().value(), event.reason().name(), event.occurredAt());
    }
}
