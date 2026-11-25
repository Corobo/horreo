package io.github.corobo.shop.orders.domain;

/**
 * Why an order was cancelled.
 */
public enum CancellationReason {
    CUSTOMER_REQUEST,
    PAYMENT_WINDOW_EXPIRED
}
