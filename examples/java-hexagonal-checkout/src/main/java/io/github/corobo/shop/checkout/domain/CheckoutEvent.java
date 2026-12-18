package io.github.corobo.shop.checkout.domain;

import java.time.Instant;

/**
 * Something that happened to a checkout, recorded by the aggregate.
 */
public sealed interface CheckoutEvent permits CheckoutPlaced, CheckoutCancelled {

    CheckoutId checkoutId();

    Instant occurredAt();
}
