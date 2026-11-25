package io.github.corobo.shop.shipping.domain;

/**
 * Life cycle of a shipment. Later states (packed, shipped, delivered) arrive with the warehouse integration.
 */
public enum ShipmentStatus {
    PREPARING
}
