package io.github.corobo.shop.shipping.infrastructure.adapter.messaging;

/**
 * Exchanges and queues this service uses, as named in the AsyncAPI document.
 */
public final class Destinations {

    /** RabbitMQ exchange of order events, owned by orders-service. */
    public static final String ORDER_EVENTS = "orders.events";

    /** Queue of this service bound to {@link #ORDER_EVENTS}. */
    public static final String ORDER_EVENTS_QUEUE = "shipping.order-events";

    /** Where messages of {@link #ORDER_EVENTS_QUEUE} go when they cannot be processed. */
    public static final String ORDER_EVENTS_DEAD_LETTERS = "shipping.order-events.dlq";

    /** Dead-letter exchange of this service. */
    public static final String DEAD_LETTER_EXCHANGE = "shipping.dead-letters";

    private Destinations() {
    }
}
