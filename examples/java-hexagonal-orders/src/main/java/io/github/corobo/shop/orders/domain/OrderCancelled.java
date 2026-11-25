package io.github.corobo.shop.orders.domain;

import java.time.Instant;

/**
 * An order was cancelled, by the customer or because its payment window expired.
 */
public record OrderCancelled(OrderId orderId, CancellationReason reason, Instant occurredAt) implements OrderEvent {
}
