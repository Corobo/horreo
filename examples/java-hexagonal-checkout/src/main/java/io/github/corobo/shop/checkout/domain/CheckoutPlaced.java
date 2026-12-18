package io.github.corobo.shop.checkout.domain;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * A customer placed a checkout.
 */
public record CheckoutPlaced(CheckoutId checkoutId, UUID customerId, List<CheckoutLine> lines, Instant occurredAt)
        implements CheckoutEvent {
}
