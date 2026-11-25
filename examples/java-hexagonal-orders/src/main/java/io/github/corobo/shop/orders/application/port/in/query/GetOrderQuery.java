package io.github.corobo.shop.orders.application.port.in.query;

import java.util.Optional;
import java.util.UUID;

/**
 * Returns an order by its id.
 */
public interface GetOrderQuery {

    Optional<OrderView> get(UUID orderId);
}
