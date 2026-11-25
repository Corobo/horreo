package io.github.corobo.shop.shipping.application.usecase.query;

import io.github.corobo.shop.shipping.application.port.in.query.FindOrderSummaryQuery;
import io.github.corobo.shop.shipping.application.port.in.query.OrderSummaryView;
import io.github.corobo.shop.shipping.application.port.out.query.OrderSummaries;
import java.util.Optional;
import java.util.UUID;

/**
 * Answers order summary lookups from the read model.
 */
public class FindOrderSummaryService implements FindOrderSummaryQuery {

    private final OrderSummaries summaries;

    public FindOrderSummaryService(OrderSummaries summaries) {
        this.summaries = summaries;
    }

    @Override
    public Optional<OrderSummaryView> find(UUID orderId) {
        return summaries.findById(orderId);
    }
}
