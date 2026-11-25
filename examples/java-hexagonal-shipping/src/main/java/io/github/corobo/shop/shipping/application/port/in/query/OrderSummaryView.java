package io.github.corobo.shop.shipping.application.port.in.query;

import java.time.Instant;
import java.util.UUID;

/**
 * Read model of an order as this service knows it from the events of orders-service. Facts may still be null if
 * only a later event has arrived.
 */
public record OrderSummaryView(UUID orderId, UUID customerId, Long totalCents, Instant placedAt, String status) {
}
