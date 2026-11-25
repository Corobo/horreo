package io.github.corobo.shop.orders.infrastructure.adapter.out.persistence;

import io.github.corobo.shop.orders.application.port.out.OrderRepository;
import io.github.corobo.shop.orders.domain.Order;
import io.github.corobo.shop.orders.domain.OrderId;
import io.github.corobo.shop.orders.domain.OrderLine;
import java.util.ArrayList;
import java.util.Optional;
import org.springframework.stereotype.Component;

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
        entity.setCustomerId(order.customerId());
        entity.setPlacedAt(order.placedAt());
        entity.setLines(new ArrayList<>(order.lines().stream()
                .map(line -> new OrderLineEmbeddable(line.sku(), line.quantity(), line.unitPriceCents()))
                .toList()));
        orders.save(entity);
    }

    @Override
    public Optional<Order> findById(OrderId id) {
        return orders.findById(id.value()).map(OrderPersistenceAdapter::toDomain);
    }

    private static Order toDomain(OrderEntity entity) {
        var lines = entity.getLines().stream()
                .map(line -> new OrderLine(line.sku(), line.quantity(), line.unitPriceCents()))
                .toList();
        return Order.restore(new OrderId(entity.getId()), entity.getCustomerId(), lines, entity.getPlacedAt());
    }
}
