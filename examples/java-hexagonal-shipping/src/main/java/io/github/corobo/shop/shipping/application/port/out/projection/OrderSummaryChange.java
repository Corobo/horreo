package io.github.corobo.shop.shipping.application.port.out.projection;

import java.time.Instant;
import java.util.UUID;

/**
 * One change to an order summary. Facts that the event does not know are null; {@code status} is the state the
 * event sets.
 */
public record OrderSummaryChange(UUID orderId, Instant eventTime, UUID customerId, Long totalCents, Instant placedAt,
        String status) {
}
