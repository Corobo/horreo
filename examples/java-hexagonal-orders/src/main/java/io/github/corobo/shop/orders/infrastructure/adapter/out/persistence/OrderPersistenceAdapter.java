package io.github.corobo.shop.orders.infrastructure.adapter.out.persistence;

import io.github.corobo.shop.orders.application.port.out.OrderRepository;
import io.github.corobo.shop.orders.domain.CustomerId;
import io.github.corobo.shop.orders.domain.Order;
import io.github.corobo.shop.orders.domain.OrderId;
import io.github.corobo.shop.orders.domain.OrderLine;
import io.github.corobo.shop.orders.domain.OrderStatus;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Component;

/**
 * Stores order aggregates with JPA. Entities never leave this package.
 */
@Component
class OrderPersistenceAdapter implements OrderRepository {

    private final OrderJpaRepository orders;

    OrderPersistenceAdapter(OrderJpaRepository orders) {
        this.orders = orders;
    }

    @Override
    public void save(Order order) {
        var entity = orders.findById(order.id().value()).orElseGet(OrderEntity::new);
        entity.setId(order.id().value());
        entity.setCustomerId(order.customerId().value());
        entity.setStatus(order.status());
        entity.setTotalCents(order.totalCents());
        entity.setPlacedAt(order.placedAt());
        entity.replaceLines(order.lines().stream()
                .map(line -> new OrderLineEmbeddable(line.sku(), line.quantity(), line.unitPriceCents()))
                .toList());
        orders.save(entity);
    }

    @Override
    public Optional<Order> findById(OrderId id) {
        return orders.findById(id.value()).map(OrderPersistenceAdapter::toDomain);
    }

    @Override
    public List<Order> findPendingPlacedUpTo(Instant placedAt) {
        return orders.findByStatusAndPlacedAtLessThanEqual(OrderStatus.PENDING, placedAt).stream()
                .map(OrderPersistenceAdapter::toDomain)
                .toList();
    }

    private static Order toDomain(OrderEntity entity) {
        return Order.restore(new OrderId(entity.getId()), new CustomerId(entity.getCustomerId()),
                entity.getLines().stream()
                        .map(line -> new OrderLine(line.getSku(), line.getQuantity(), line.getUnitPriceCents()))
                        .toList(),
                entity.getPlacedAt(), entity.getStatus());
    }
}
