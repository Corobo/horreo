package io.github.corobo.shop.shipping.infrastructure.adapter.out.persistence;

import io.github.corobo.shop.shipping.application.port.out.ShipmentRepository;
import io.github.corobo.shop.shipping.domain.OrderId;
import io.github.corobo.shop.shipping.domain.Shipment;
import io.github.corobo.shop.shipping.domain.ShipmentId;
import java.util.Optional;
import org.springframework.stereotype.Component;

/**
 * Stores shipment aggregates with JPA. Entities never leave this package.
 */
@Component
class ShipmentPersistenceAdapter implements ShipmentRepository {

    private final ShipmentJpaRepository shipments;

    ShipmentPersistenceAdapter(ShipmentJpaRepository shipments) {
        this.shipments = shipments;
    }

    @Override
    public void save(Shipment shipment) {
        var entity = shipments.findById(shipment.id().value()).orElseGet(ShipmentEntity::new);
        entity.setId(shipment.id().value());
        entity.setOrderId(shipment.orderId().value());
        entity.setStatus(shipment.status());
        entity.setPreparedAt(shipment.preparedAt());
        shipments.save(entity);
    }

    @Override
    public boolean saveIfAbsent(Shipment shipment) {
        return shipments.insertIfAbsent(shipment.id().value(), shipment.orderId().value(), shipment.status().name(),
                shipment.preparedAt()) == 1;
    }

    @Override
    public Optional<Shipment> findByOrderId(OrderId orderId) {
        return shipments.findByOrderId(orderId.value()).map(entity -> Shipment.restore(new ShipmentId(entity.getId()),
                new OrderId(entity.getOrderId()), entity.getPreparedAt(), entity.getStatus()));
    }
}
