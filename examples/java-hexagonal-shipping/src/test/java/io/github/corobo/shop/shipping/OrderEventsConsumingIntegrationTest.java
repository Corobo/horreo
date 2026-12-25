package io.github.corobo.shop.shipping;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.willThrow;

import io.github.corobo.shop.shipping.application.port.in.query.FindOrderSummaryQuery;
import io.github.corobo.shop.shipping.infrastructure.adapter.messaging.Destinations;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Publishes order events to RabbitMQ as orders-service would and checks what the service does with them.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class OrderEventsConsumingIntegrationTest {

    private static final String ORDER_PLACED = "io.github.corobo.shop.orders.order-placed.v1";
    private static final String ORDER_CANCELLED = "io.github.corobo.shop.orders.order-cancelled.v1";

    @Autowired
    RabbitTemplate rabbit;

    @Autowired
    JdbcClient jdbc;

    @Autowired
    FindOrderSummaryQuery orderSummaries;

    @MockitoSpyBean
    TransactionTemplate transaction;

    @Test
    void preparesOneShipmentPerOrderEvenWhenTheEventIsDeliveredTwice() {
        var orderId = UUID.randomUUID();
        var eventId = UUID.randomUUID().toString();
        send(ORDER_PLACED, orderPlaced(eventId, orderId));
        // The same id with other data: only the inbox can stop it.
        var repeatedOrderId = UUID.randomUUID();
        send(ORDER_PLACED, orderPlaced(eventId, repeatedOrderId));
        var laterOrderId = UUID.randomUUID();
        send(ORDER_PLACED, orderPlaced(UUID.randomUUID().toString(), laterOrderId));

        await().atMost(Duration.ofSeconds(30)).until(() -> shipmentsOf(laterOrderId) == 1);
        assertThat(shipmentsOf(orderId)).isEqualTo(1);
        assertThat(shipmentsOf(repeatedOrderId)).isZero();
        assertThat(jdbc.sql("select count(*) from inbox_event where event_id = :id").param("id", eventId)
                .query(Long.class).single()).isEqualTo(1);
    }

    @Test
    void keepsTheOrderSummaryCancelledWhenTheCancellationArrivesFirst() {
        var orderId = UUID.randomUUID();
        send(ORDER_CANCELLED, """
                {"specversion": "1.0", "id": "%s", "source": "/orders-service", "type": "%s",
                 "subject": "%s", "time": "2026-11-25T10:05:00Z", "datacontenttype": "application/json",
                 "data": {"orderId": "%s", "reason": "CUSTOMER_REQUEST", "cancelledAt": "2026-11-25T10:05:00Z"}}
                """.formatted(UUID.randomUUID(), ORDER_CANCELLED, orderId, orderId));
        send(ORDER_PLACED, orderPlaced(UUID.randomUUID().toString(), orderId));

        await().atMost(Duration.ofSeconds(30)).until(() -> shipmentsOf(orderId) == 1);
        assertThat(orderSummaries.find(orderId)).get().satisfies(summary -> {
            assertThat(summary.status()).isEqualTo("CANCELLED");
            assertThat(summary.totalCents()).isEqualTo(2400L);
        });
    }

    @Test
    void sendsAnUnreadableMessageToTheDeadLetterQueue() {
        send(ORDER_PLACED, "not an envelope");

        await().atMost(Duration.ofSeconds(30)).untilAsserted(() -> {
            Message dead = rabbit.receive(Destinations.ORDER_EVENTS_DEAD_LETTERS, 500);
            assertThat(dead).isNotNull();
            assertThat(new String(dead.getBody(), StandardCharsets.UTF_8)).isEqualTo("not an envelope");
        });
    }

    @Test
    void waitsForADatabaseThatCannotBeReached() {
        var unreachable = new CannotCreateTransactionException("No connection");
        // One failure more than the attempts an event gets.
        willThrow(unreachable, unreachable, unreachable, unreachable).willCallRealMethod()
                .given(transaction).executeWithoutResult(any());
        var orderId = UUID.randomUUID();

        send(ORDER_PLACED, orderPlaced(UUID.randomUUID().toString(), orderId));

        await().atMost(Duration.ofSeconds(30)).until(() -> shipmentsOf(orderId) == 1);
    }

    private void send(String routingKey, String body) {
        rabbit.send(Destinations.ORDER_EVENTS, routingKey, MessageBuilder.withBody(body.getBytes(StandardCharsets.UTF_8))
                .setContentType("application/cloudevents+json")
                .build());
    }

    private long shipmentsOf(UUID orderId) {
        return jdbc.sql("select count(*) from shipment where order_id = :id").param("id", orderId)
                .query(Long.class).single();
    }

    private static String orderPlaced(String eventId, UUID orderId) {
        return """
                {"specversion": "1.0", "id": "%s", "source": "/orders-service", "type": "%s",
                 "subject": "%s", "time": "2026-11-25T10:00:00Z", "datacontenttype": "application/json",
                 "data": {"orderId": "%s", "customerId": "%s", "totalCents": 2400}}
                """.formatted(eventId, ORDER_PLACED, orderId, orderId, UUID.randomUUID());
    }
}
