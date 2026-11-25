package io.github.corobo.shop.orders.application.port.out;

import io.github.corobo.shop.orders.domain.Order;

/**
 * Tells the rest of the application what happened to an order, in the same transaction as the change.
 */
public interface OrderEvents {

    void placed(Order order);
}
