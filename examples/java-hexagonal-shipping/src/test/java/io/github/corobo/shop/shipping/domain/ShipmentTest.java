package io.github.corobo.shop.shipping.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ShipmentTest {

    @Test
    void aNewShipmentIsBeingPrepared() {
        var now = Instant.parse("2026-11-25T10:00:00Z");
        var shipment = Shipment.prepare(ShipmentId.newId(), new OrderId(UUID.randomUUID()), now);

        assertThat(shipment.status()).isEqualTo(ShipmentStatus.PREPARING);
        assertThat(shipment.preparedAt()).isEqualTo(now);
    }
}
