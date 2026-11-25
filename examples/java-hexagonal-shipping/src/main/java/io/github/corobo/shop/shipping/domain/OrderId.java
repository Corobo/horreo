package io.github.corobo.shop.shipping.domain;

import java.util.Objects;
import java.util.UUID;

/**
 * Identity of the order a shipment delivers. Orders belong to orders-service.
 */
public record OrderId(UUID value) {

    public OrderId {
        Objects.requireNonNull(value, "value");
    }
}
