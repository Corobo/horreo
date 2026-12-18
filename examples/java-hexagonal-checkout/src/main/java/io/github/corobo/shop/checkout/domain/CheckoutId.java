package io.github.corobo.shop.checkout.domain;

import java.util.Objects;
import java.util.UUID;

/**
 * Identity of a checkout.
 */
public record CheckoutId(UUID value) {

    public CheckoutId {
        Objects.requireNonNull(value, "value");
    }

    public static CheckoutId newId() {
        return new CheckoutId(UUID.randomUUID());
    }
}
