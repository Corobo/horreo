package io.github.corobo.shop.orders.application.port.out.query;

import io.github.corobo.shop.orders.application.port.in.query.OrderView;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Reads order views straight from storage, without loading the aggregate.
 */
public interface OrderViews {

    Optional<OrderView> findById(UUID orderId);

    /**
     * Ids of the pending orders placed at or before the given instant, the oldest first.
     */
    List<UUID> findPendingPlacedUpTo(Instant placedAt);
}
