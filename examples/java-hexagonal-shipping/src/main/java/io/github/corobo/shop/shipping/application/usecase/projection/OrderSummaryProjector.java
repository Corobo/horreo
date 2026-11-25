package io.github.corobo.shop.shipping.application.usecase.projection;

import io.github.corobo.shop.shipping.application.port.in.projection.OrderCancelledFact;
import io.github.corobo.shop.shipping.application.port.in.projection.OrderPlacedFact;
import io.github.corobo.shop.shipping.application.port.in.projection.OrderSummaryProjection;
import io.github.corobo.shop.shipping.application.port.out.projection.OrderSummaryChange;
import io.github.corobo.shop.shipping.application.port.out.projection.OrderSummaryStore;

/**
 * Decides what each order event contributes to the order summary.
 */
public class OrderSummaryProjector implements OrderSummaryProjection {

    static final String PENDING = "PENDING";
    static final String CANCELLED = "CANCELLED";

    private final OrderSummaryStore store;

    public OrderSummaryProjector(OrderSummaryStore store) {
        this.store = store;
    }

    @Override
    public void orderPlaced(OrderPlacedFact fact) {
        store.apply(new OrderSummaryChange(fact.orderId(), fact.occurredAt(), fact.customerId(), fact.totalCents(),
                fact.occurredAt(), PENDING));
    }

    @Override
    public void orderCancelled(OrderCancelledFact fact) {
        store.apply(new OrderSummaryChange(fact.orderId(), fact.occurredAt(), null, null, null, CANCELLED));
    }
}
