package io.github.corobo.shop.shipping.domain;

import java.util.Objects;
import java.util.UUID;

/**
 * Identity of a shipment.
 */
public record ShipmentId(UUID value) {

    public ShipmentId {
        Objects.requireNonNull(value, "value");
    }

    public static ShipmentId newId() {
        return new ShipmentId(UUID.randomUUID());
    }
}
