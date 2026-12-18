package io.github.corobo.shop.checkout.domain;

/**
 * Where the fulfilment of a checkout stands. {@code COMPLETED} and {@code CANCELLED} are final.
 */
public enum FulfilmentStep {
    RESERVING_STOCK,
    CHARGING_PAYMENT,
    COMPLETED,
    CANCELLED
}
