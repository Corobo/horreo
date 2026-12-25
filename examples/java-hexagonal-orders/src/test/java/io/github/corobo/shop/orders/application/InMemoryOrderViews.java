package io.github.corobo.shop.orders.application;

import io.github.corobo.shop.orders.application.port.in.query.OrderView;
import io.github.corobo.shop.orders.application.port.out.query.OrderViews;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Fake of {@link OrderViews} for use case tests.
 */
public class InMemoryOrderViews implements OrderViews {

    private final List<OrderView> views = new ArrayList<>();

    public void add(OrderView view) {
        views.add(view);
    }

    @Override
    public Optional<OrderView> findById(UUID orderId) {
        return views.stream().filter(view -> view.id().equals(orderId)).findFirst();
    }

    @Override
    public List<UUID> findPendingPlacedUpTo(Instant placedAt) {
        return views.stream()
                .filter(view -> view.status().equals("PENDING") && !view.placedAt().isAfter(placedAt))
                .sorted(Comparator.comparing(OrderView::placedAt))
                .map(OrderView::id)
                .toList();
    }
}
