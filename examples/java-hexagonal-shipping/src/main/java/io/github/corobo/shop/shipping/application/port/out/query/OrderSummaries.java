package io.github.corobo.shop.shipping.application.port.out.query;

import io.github.corobo.shop.shipping.application.port.in.query.OrderSummaryView;
import java.util.Optional;
import java.util.UUID;

/**
 * Reads order summaries.
 */
public interface OrderSummaries {

    Optional<OrderSummaryView> findById(UUID orderId);
}
