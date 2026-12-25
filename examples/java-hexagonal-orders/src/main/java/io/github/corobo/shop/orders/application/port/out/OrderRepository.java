package io.github.corobo.shop.orders.application.port.out;

import io.github.corobo.shop.orders.domain.Order;
import io.github.corobo.shop.orders.domain.OrderId;
import java.util.Optional;

/**
 * Stores and loads order aggregates.
 */
public interface OrderRepository {

    void save(Order order);

    Optional<Order> findById(OrderId id);
}
