package io.github.corobo.shop.orders;

import java.time.Instant;
import java.util.UUID;

/**
 * Published when an order has been placed. Part of the module's public API: other modules may listen to it.
 */
public record OrderPlaced(UUID orderId, UUID customerId, long totalCents, Instant placedAt) {
}
