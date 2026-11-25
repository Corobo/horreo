package io.github.corobo.shop.orders.infrastructure.adapter.messaging;

/**
 * Topics and exchanges of this service, as named in the AsyncAPI document.
 */
public final class Destinations {

    /** Kafka topic of order events. */
    public static final String ORDER_EVENTS = "orders.order-events";

    private Destinations() {
    }
}
