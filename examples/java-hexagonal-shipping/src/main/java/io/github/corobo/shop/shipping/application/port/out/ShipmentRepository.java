package io.github.corobo.shop.shipping.application.port.out;

import io.github.corobo.shop.shipping.domain.OrderId;
import io.github.corobo.shop.shipping.domain.Shipment;
import java.util.Optional;

/**
 * Stores and loads shipment aggregates.
 */
public interface ShipmentRepository {

    void save(Shipment shipment);

    Optional<Shipment> findByOrderId(OrderId orderId);
}
