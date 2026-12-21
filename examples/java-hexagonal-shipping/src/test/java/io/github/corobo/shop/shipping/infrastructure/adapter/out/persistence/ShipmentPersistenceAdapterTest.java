package io.github.corobo.shop.shipping.infrastructure.adapter.out.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.corobo.shop.shipping.TestcontainersConfiguration;
import io.github.corobo.shop.shipping.application.port.out.ShipmentRepository;
import io.github.corobo.shop.shipping.domain.OrderId;
import io.github.corobo.shop.shipping.domain.Shipment;
import io.github.corobo.shop.shipping.domain.ShipmentId;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;

@DataJpaTest
@Import({TestcontainersConfiguration.class, ShipmentPersistenceAdapter.class})
class ShipmentPersistenceAdapterTest {

    @Autowired
    ShipmentRepository shipments;

    @Autowired
    TestEntityManager entityManager;

    @Test
    void storesAndFindsAShipmentByItsOrder() {
        var shipment = Shipment.prepare(ShipmentId.newId(), new OrderId(UUID.randomUUID()),
                Instant.now().truncatedTo(ChronoUnit.MICROS));

        shipments.save(shipment);
        entityManager.flush();
        entityManager.clear();

        assertThat(shipments.findByOrderId(shipment.orderId())).get().usingRecursiveComparison().isEqualTo(shipment);
        assertThat(shipments.findByOrderId(new OrderId(UUID.randomUUID()))).isEmpty();
    }

    @Test
    void storesAShipmentOnlyWhenItsOrderHasNone() {
        var first = Shipment.prepare(ShipmentId.newId(), new OrderId(UUID.randomUUID()),
                Instant.now().truncatedTo(ChronoUnit.MICROS));
        var second = Shipment.prepare(ShipmentId.newId(), first.orderId(), first.preparedAt().plusSeconds(60));

        assertThat(shipments.saveIfAbsent(first)).isTrue();
        assertThat(shipments.saveIfAbsent(second)).isFalse();
        entityManager.flush();
        entityManager.clear();

        assertThat(shipments.findByOrderId(first.orderId())).get().usingRecursiveComparison().isEqualTo(first);
    }
}
