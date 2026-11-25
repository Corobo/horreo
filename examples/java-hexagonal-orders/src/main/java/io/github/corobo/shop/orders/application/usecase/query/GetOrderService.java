package io.github.corobo.shop.orders.application.usecase.query;

import io.github.corobo.shop.orders.application.port.in.query.GetOrderQuery;
import io.github.corobo.shop.orders.application.port.in.query.OrderView;
import io.github.corobo.shop.orders.application.port.out.query.OrderViews;
import java.util.Optional;
import java.util.UUID;

/**
 * Answers order lookups from the read port.
 */
public class GetOrderService implements GetOrderQuery {

    private final OrderViews views;

    public GetOrderService(OrderViews views) {
        this.views = views;
    }

    @Override
    public Optional<OrderView> get(UUID orderId) {
        return views.findById(orderId);
    }
}
