package io.github.corobo.shop.orders.application;

import io.github.corobo.shop.orders.application.port.out.OrderRepository;
import io.github.corobo.shop.orders.domain.Order;
import io.github.corobo.shop.orders.domain.OrderId;
import io.github.corobo.shop.orders.domain.OrderStatus;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Fake of {@link OrderRepository} for use case tests.
 */
public class InMemoryOrderRepository implements OrderRepository {

    private final Map<OrderId, Order> orders = new LinkedHashMap<>();

    @Override
    public void save(Order order) {
        orders.put(order.id(), order);
    }

    @Override
    public Optional<Order> findById(OrderId id) {
        return Optional.ofNullable(orders.get(id));
    }

    @Override
    public List<Order> findPendingPlacedUpTo(Instant placedAt) {
        return orders.values().stream()
                .filter(order -> order.status() == OrderStatus.PENDING && !order.placedAt().isAfter(placedAt))
                .toList();
    }
}
