package io.github.corobo.shop.shipping.application;

import io.github.corobo.shop.shipping.application.port.out.ShipmentRepository;
import io.github.corobo.shop.shipping.domain.OrderId;
import io.github.corobo.shop.shipping.domain.Shipment;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Fake of {@link ShipmentRepository} for use case tests.
 */
public class InMemoryShipmentRepository implements ShipmentRepository {

    private final Map<OrderId, Shipment> shipments = new LinkedHashMap<>();

    @Override
    public void save(Shipment shipment) {
        shipments.put(shipment.orderId(), shipment);
    }

    @Override
    public boolean saveIfAbsent(Shipment shipment) {
        return shipments.putIfAbsent(shipment.orderId(), shipment) == null;
    }

    @Override
    public Optional<Shipment> findByOrderId(OrderId orderId) {
        return Optional.ofNullable(shipments.get(orderId));
    }

    public List<Shipment> all() {
        return List.copyOf(shipments.values());
    }
}
