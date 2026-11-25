package io.github.corobo.shop.shipping.application.port.in.projection;

import java.time.Instant;
import java.util.UUID;

/**
 * What an order-cancelled event says, as far as the order summary is concerned.
 */
public record OrderCancelledFact(UUID orderId, Instant occurredAt) {
}
