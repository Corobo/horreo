package io.github.corobo.shop.shipping.infrastructure.adapter.in.messaging;

import java.util.UUID;

/**
 * The fields of {@code io.github.corobo.shop.orders.order-placed.v1} this service reads.
 */
record OrderPlacedV1(UUID orderId, UUID customerId, long totalCents) {
}
