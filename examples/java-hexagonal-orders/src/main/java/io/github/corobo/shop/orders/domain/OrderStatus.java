package io.github.corobo.shop.orders.domain;

/**
 * Life cycle of an order. An order waits for payment until it is cancelled or expires.
 */
public enum OrderStatus {
    PENDING,
    CANCELLED
}
