package io.github.corobo.shop.checkout.infrastructure.adapter.out.messaging;

import io.github.corobo.shop.checkout.domain.CheckoutCancelled;
import java.time.Instant;
import java.util.UUID;

/**
 * Payload of {@code checkout-cancelled.v1}: a placed checkout was cancelled, for a reason.
 */
record CheckoutCancelledV1(UUID checkoutId, String reason, Instant cancelledAt) {

    static CheckoutCancelledV1 from(CheckoutCancelled event) {
        return new CheckoutCancelledV1(event.checkoutId().value(), event.reason(), event.occurredAt());
    }
}
