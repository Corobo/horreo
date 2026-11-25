package io.github.corobo.shop.orders.application.port.in;

import io.github.corobo.shop.orders.domain.OrderId;

/**
 * Places an order if every item is in stock.
 */
public interface PlaceOrderUseCase {

    OrderId place(PlaceOrderCommand command);
}
