package io.github.corobo.shop.shipping.application.port.out;

import io.github.corobo.shop.shipping.domain.OrderId;
import io.github.corobo.shop.shipping.domain.Shipment;
import java.util.Optional;

/**
 * Stores and loads shipment aggregates.
 */
public interface ShipmentRepository {

    void save(Shipment shipment);

    /**
     * Stores the shipment unless its order already has one, and says whether it stored it. Two calls at the same
     * time for the same order store one shipment and neither fails.
     */
    boolean saveIfAbsent(Shipment shipment);

    Optional<Shipment> findByOrderId(OrderId orderId);
}
