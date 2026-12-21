package io.github.corobo.shop.shipping;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.corobo.shop.shipping.application.port.in.command.PrepareShipmentCommand;
import io.github.corobo.shop.shipping.application.port.in.command.PrepareShipmentUseCase;
import io.github.corobo.shop.shipping.domain.OrderId;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * Two requests to prepare the shipment of the same order at the same moment, each in its own transaction, as two
 * events with different ids about one order would run them.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class PrepareShipmentConcurrencyIntegrationTest {

    private static final int ROUNDS = 20;

    @Autowired
    PrepareShipmentUseCase prepareShipment;

    @Autowired
    JdbcClient jdbc;

    private final List<UUID> orderIds = new ArrayList<>();

    @AfterEach
    void deleteTheShipments() {
        orderIds.forEach(orderId -> jdbc.sql("delete from shipment where order_id = ?").param(orderId).update());
    }

    @Test
    void preparesOneShipmentWhenTheSameOrderArrivesTwiceAtTheSameTime() throws Exception {
        try (var executor = Executors.newFixedThreadPool(2)) {
            for (int round = 0; round < ROUNDS; round++) {
                var orderId = UUID.randomUUID();
                orderIds.add(orderId);
                var start = new CyclicBarrier(2);
                Callable<Void> delivery = () -> {
                    start.await(10, TimeUnit.SECONDS);
                    prepareShipment.prepare(new PrepareShipmentCommand(new OrderId(orderId)));
                    return null;
                };

                var first = executor.submit(delivery);
                var second = executor.submit(delivery);

                // get() rethrows what a delivery threw: neither may fail
                first.get(30, TimeUnit.SECONDS);
                second.get(30, TimeUnit.SECONDS);
                assertThat(jdbc.sql("select count(*) from shipment where order_id = ?").param(orderId)
                        .query(Long.class).single()).isEqualTo(1);
            }
        }
    }
}
