package io.github.corobo.shop.checkout.infrastructure.adapter.messaging;

/**
 * Topics and exchanges of this service, as named in the AsyncAPI document.
 */
public final class Destinations {

    /** Kafka topic of checkout events. */
    public static final String CHECKOUT_EVENTS = "checkout.checkout-events";

    /** Kafka topic of stock events, owned by inventory-service: the replies to stock commands. */
    public static final String STOCK_EVENTS = "inventory.stock-events";

    /** Kafka topic of payment events, owned by payments-service: the replies to payment commands. */
    public static final String PAYMENT_EVENTS = "payments.payment-events";

    /** Kafka topic of stock commands, owned by inventory-service. */
    public static final String STOCK_COMMANDS = "inventory.stock-commands";

    /** Kafka topic of payment commands, owned by payments-service. */
    public static final String PAYMENT_COMMANDS = "payments.payment-commands";

    private Destinations() {
    }
}
