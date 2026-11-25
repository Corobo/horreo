package io.github.corobo.shop.shipping.application.usecase.command;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.corobo.shop.shipping.application.InMemoryShipmentRepository;
import io.github.corobo.shop.shipping.application.port.in.command.PrepareShipmentCommand;
import io.github.corobo.shop.shipping.domain.OrderId;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class PrepareShipmentServiceTest {

    private final InMemoryShipmentRepository shipments = new InMemoryShipmentRepository();
    private final PrepareShipmentService service =
            new PrepareShipmentService(shipments, Clock.fixed(Instant.parse("2026-11-25T10:00:00Z"), ZoneOffset.UTC));

    @Test
    void preparesOneShipmentPerOrder() {
        var command = new PrepareShipmentCommand(new OrderId(UUID.randomUUID()));

        service.prepare(command);
        service.prepare(command);

        assertThat(shipments.all()).singleElement()
                .satisfies(shipment -> assertThat(shipment.orderId()).isEqualTo(command.orderId()));
    }
}
