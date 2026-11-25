package io.github.corobo.shop.orders.application.port.out;

import io.github.corobo.shop.orders.domain.Order;

/**
 * Reserves the stock an order needs, all or nothing.
 */
public interface StockReservations {

    boolean reserveFor(Order order);
}
