package io.github.corobo.shop.orders.application.port.in.command;

import io.github.corobo.shop.orders.domain.OrderId;

/**
 * Places a new order for a customer.
 */
public interface PlaceOrderUseCase {

    OrderId place(PlaceOrderCommand command);
}
