package io.github.corobo.shop.orders.domain;

/**
 * Raised when an order is looked up by an id that does not exist.
 */
public class OrderNotFoundException extends RuntimeException {

    public OrderNotFoundException(OrderId id) {
        super("Order " + id.value() + " does not exist");
    }
}
