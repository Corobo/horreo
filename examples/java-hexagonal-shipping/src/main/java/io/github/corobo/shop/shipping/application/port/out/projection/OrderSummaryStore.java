package io.github.corobo.shop.shipping.application.port.out.projection;

/**
 * Writes order summaries.
 */
public interface OrderSummaryStore {

    /**
     * Applies a change atomically: known facts are filled in, and the status changes only if the change is newer
     * than the last one applied to that order.
     */
    void apply(OrderSummaryChange change);
}
