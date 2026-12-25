package io.github.corobo.shop.orders.infrastructure.adapter.out.persistence;

import io.github.corobo.shop.orders.application.port.in.query.OrderView;
import io.github.corobo.shop.orders.application.port.out.query.OrderViews;
import io.github.corobo.shop.orders.domain.OrderStatus;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Reads order views from the stored state, without building the aggregate.
 */
@Component
class OrderViewsAdapter implements OrderViews {

    private final OrderJpaRepository orders;

    OrderViewsAdapter(OrderJpaRepository orders) {
        this.orders = orders;
    }

    @Override
    public Optional<OrderView> findById(UUID orderId) {
        return orders.findById(orderId).map(OrderViewsAdapter::toView);
    }

    @Override
    public List<UUID> findPendingPlacedUpTo(Instant placedAt) {
        return orders.findIdsByStatusPlacedUpTo(OrderStatus.PENDING, placedAt);
    }

    private static OrderView toView(OrderEntity entity) {
        return new OrderView(entity.getId(), entity.getCustomerId(), entity.getStatus().name(), entity.getTotalCents(),
                entity.getPlacedAt(), entity.getLines().stream()
                        .map(line -> new OrderView.Line(line.getSku(), line.getQuantity(), line.getUnitPriceCents()))
                        .toList());
    }
}
