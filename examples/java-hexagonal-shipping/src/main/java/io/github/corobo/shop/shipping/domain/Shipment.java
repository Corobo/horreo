package io.github.corobo.shop.shipping.domain;

import java.time.Instant;
import java.util.Objects;

/**
 * Aggregate root: the shipment of one order. There is at most one shipment per order.
 */
public final class Shipment {

    private final ShipmentId id;
    private final OrderId orderId;
    private final Instant preparedAt;
    private final ShipmentStatus status;

    private Shipment(ShipmentId id, OrderId orderId, Instant preparedAt, ShipmentStatus status) {
        this.id = Objects.requireNonNull(id, "id");
        this.orderId = Objects.requireNonNull(orderId, "orderId");
        this.preparedAt = Objects.requireNonNull(preparedAt, "preparedAt");
        this.status = Objects.requireNonNull(status, "status");
    }

    /**
     * Starts preparing the shipment of an order.
     */
    public static Shipment prepare(ShipmentId id, OrderId orderId, Instant now) {
        return new Shipment(id, orderId, now, ShipmentStatus.PREPARING);
    }

    /**
     * Rebuilds a shipment from stored state.
     */
    public static Shipment restore(ShipmentId id, OrderId orderId, Instant preparedAt, ShipmentStatus status) {
        return new Shipment(id, orderId, preparedAt, status);
    }

    public ShipmentId id() {
        return id;
    }

    public OrderId orderId() {
        return orderId;
    }

    public Instant preparedAt() {
        return preparedAt;
    }

    public ShipmentStatus status() {
        return status;
    }
}
