package io.github.corobo.shop.shipping.application.port.in.query;

import java.util.Optional;
import java.util.UUID;

/**
 * Returns the summary of an order, if any event about it has arrived.
 */
public interface FindOrderSummaryQuery {

    Optional<OrderSummaryView> find(UUID orderId);
}
