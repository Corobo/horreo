package io.github.corobo.shop.shipping.application.port.in.projection;

import java.time.Instant;
import java.util.UUID;

/**
 * What an order-placed event says, as far as the order summary is concerned.
 */
public record OrderPlacedFact(UUID orderId, UUID customerId, long totalCents, Instant occurredAt) {
}
