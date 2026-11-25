package io.github.corobo.shop.orders.domain;

import java.time.Instant;

/**
 * Something that happened to an order, recorded by the aggregate.
 */
public sealed interface OrderEvent permits OrderPlaced, OrderCancelled {

    OrderId orderId();

    Instant occurredAt();
}
