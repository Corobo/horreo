package io.github.corobo.shop.inventory.shared.messaging;

/**
 * Topics this service uses, as named in the AsyncAPI document.
 */
public final class Destinations {

    /** Kafka topic of order events, owned by orders-service. */
    public static final String ORDER_EVENTS = "orders.order-events";

    /** Where records of {@link #ORDER_EVENTS} go when this service cannot process them. */
    public static final String ORDER_EVENTS_DEAD_LETTERS = "orders.order-events.inventory.dlt";

    private Destinations() {
    }
}
