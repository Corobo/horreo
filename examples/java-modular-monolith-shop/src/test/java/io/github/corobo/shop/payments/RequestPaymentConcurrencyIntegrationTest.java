package io.github.corobo.shop.payments;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.corobo.shop.TestcontainersConfiguration;
import io.github.corobo.shop.payments.application.port.in.GetPaymentUseCase;
import io.github.corobo.shop.payments.application.port.in.RequestPaymentUseCase;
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
 * Two requests for the payment of the same order at the same moment, each in its own transaction, as two deliveries
 * of one {@code OrderPlaced} event would run them.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class RequestPaymentConcurrencyIntegrationTest {

    private static final int ROUNDS = 20;

    @Autowired
    RequestPaymentUseCase requestPayment;

    @Autowired
    GetPaymentUseCase getPayment;

    @Autowired
    JdbcClient jdbc;

    private final List<UUID> orderIds = new ArrayList<>();

    @AfterEach
    void deleteThePayments() {
        orderIds.forEach(orderId -> jdbc.sql("delete from payments_payment where order_id = ?").param(orderId).update());
    }

    @Test
    void requestsOnePaymentWhenTheSameOrderArrivesTwiceAtTheSameTime() throws Exception {
        try (var executor = Executors.newFixedThreadPool(2)) {
            for (int round = 0; round < ROUNDS; round++) {
                var orderId = UUID.randomUUID();
                orderIds.add(orderId);
                var start = new CyclicBarrier(2);
                Callable<Void> delivery = () -> {
                    start.await(10, TimeUnit.SECONDS);
                    requestPayment.request(orderId, 2400);
                    return null;
                };

                var first = executor.submit(delivery);
                var second = executor.submit(delivery);

                // get() rethrows what a delivery threw: neither may fail
                first.get(30, TimeUnit.SECONDS);
                second.get(30, TimeUnit.SECONDS);
                assertThat(getPayment.getByOrder(orderId).amountCents()).isEqualTo(2400);
            }
        }
    }
}
