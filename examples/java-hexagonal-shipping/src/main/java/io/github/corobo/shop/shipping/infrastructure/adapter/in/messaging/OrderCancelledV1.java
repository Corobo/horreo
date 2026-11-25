package io.github.corobo.shop.shipping.infrastructure.adapter.in.messaging;

import java.util.UUID;

/**
 * The fields of {@code io.github.corobo.shop.orders.order-cancelled.v1} this service reads.
 */
record OrderCancelledV1(UUID orderId) {
}
