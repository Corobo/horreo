package io.github.corobo.shop.checkout.domain;

import java.time.Instant;

/**
 * A placed checkout was cancelled, for a reason.
 */
public record CheckoutCancelled(CheckoutId checkoutId, String reason, Instant occurredAt) implements CheckoutEvent {
}
