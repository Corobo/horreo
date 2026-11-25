package io.github.corobo.shop.orders.domain;

/**
 * Raised when an order that is already cancelled is asked to change.
 */
public class OrderAlreadyCancelledException extends RuntimeException {

    public OrderAlreadyCancelledException(OrderId id) {
        super("Order " + id.value() + " is already cancelled");
    }
}
