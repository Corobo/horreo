package io.github.corobo.shop.shipping.application.port.in.projection;

/**
 * Keeps the order summary read model up to date from the events of orders-service.
 */
public interface OrderSummaryProjection {

    void orderPlaced(OrderPlacedFact fact);

    void orderCancelled(OrderCancelledFact fact);
}
