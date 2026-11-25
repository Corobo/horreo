package io.github.corobo.shop.shipping.application.usecase.command;

import io.github.corobo.shop.shipping.application.port.in.command.PrepareShipmentCommand;
import io.github.corobo.shop.shipping.application.port.in.command.PrepareShipmentUseCase;
import io.github.corobo.shop.shipping.application.port.out.ShipmentRepository;
import io.github.corobo.shop.shipping.domain.Shipment;
import io.github.corobo.shop.shipping.domain.ShipmentId;
import java.time.Clock;

/**
 * Creates the shipment of an order unless it already exists.
 */
public class PrepareShipmentService implements PrepareShipmentUseCase {

    private final ShipmentRepository shipments;
    private final Clock clock;

    public PrepareShipmentService(ShipmentRepository shipments, Clock clock) {
        this.shipments = shipments;
        this.clock = clock;
    }

    @Override
    public void prepare(PrepareShipmentCommand command) {
        if (shipments.findByOrderId(command.orderId()).isPresent()) {
            return;
        }
        shipments.save(Shipment.prepare(ShipmentId.newId(), command.orderId(), clock.instant()));
    }
}
