package io.github.corobo.shop.checkout.domain;

import java.util.Objects;
import java.util.UUID;

/**
 * One line of a checkout: a quantity of a product at a unit price. The product belongs to another service and is
 * referred to by its id.
 */
public record CheckoutLine(UUID productId, int quantity, Money unitPrice) {

    public CheckoutLine {
        Objects.requireNonNull(productId, "productId");
        Objects.requireNonNull(unitPrice, "unitPrice");
        if (quantity < 1) {
            throw new IllegalArgumentException("A checkout line has a quantity of at least 1");
        }
    }
}
