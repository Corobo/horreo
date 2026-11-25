package io.github.corobo.shop.orders.application.port.out.query;

import io.github.corobo.shop.orders.application.port.in.query.OrderView;
import java.util.Optional;
import java.util.UUID;

/**
 * Reads order views straight from storage, without loading the aggregate.
 */
public interface OrderViews {

    Optional<OrderView> findById(UUID orderId);
}
