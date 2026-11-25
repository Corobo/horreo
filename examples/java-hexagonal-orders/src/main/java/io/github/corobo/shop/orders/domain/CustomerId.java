package io.github.corobo.shop.orders.domain;

import java.util.Objects;
import java.util.UUID;

/**
 * Identity of the customer who placed an order. Customers belong to another service.
 */
public record CustomerId(UUID value) {

    public CustomerId {
        Objects.requireNonNull(value, "value");
    }
}
