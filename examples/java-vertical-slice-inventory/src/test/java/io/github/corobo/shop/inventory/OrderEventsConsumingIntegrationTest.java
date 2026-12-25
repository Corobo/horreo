package io.github.corobo.shop.inventory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.willThrow;

import io.github.corobo.shop.inventory.shared.messaging.Destinations;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.kafka.core.ConsumerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Publishes order events to Kafka as orders-service would and checks what the service does with them.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class OrderEventsConsumingIntegrationTest {

    private static final String ORDER_PLACED = "io.github.corobo.shop.orders.order-placed.v1";

    @Autowired
    KafkaTemplate<String, String> kafka;

    @Autowired
    ConsumerFactory<String, String> consumers;

    @Autowired
    JdbcClient jdbc;

    @MockitoSpyBean
    TransactionTemplate transaction;

    @Test
    void reservesTheStockOfAnOrderOnceEvenWhenTheEventIsDeliveredTwice() {
        var sku = "MUG-" + UUID.randomUUID();
        jdbc.sql("insert into stock_item (sku, on_hand, reserved) values (:sku, 5, 0)").param("sku", sku).update();
        var orderId = UUID.randomUUID();
        var eventId = UUID.randomUUID().toString();
        send(orderId, orderPlaced(eventId, orderId, sku, 2));
        // The same id with other data: only the inbox can stop it.
        var repeatedOrderId = UUID.randomUUID();
        send(orderId, orderPlaced(eventId, repeatedOrderId, sku, 1));
        var tooLargeOrderId = UUID.randomUUID();
        send(tooLargeOrderId, orderPlaced(UUID.randomUUID().toString(), tooLargeOrderId, sku, 4));

        await().atMost(Duration.ofSeconds(30)).until(() -> "REJECTED".equals(outcomeOf(tooLargeOrderId)));
        assertThat(outcomeOf(orderId)).isEqualTo("RESERVED");
        assertThat(outcomeOf(repeatedOrderId)).isNull();
        assertThat(jdbc.sql("select reserved from stock_item where sku = :sku").param("sku", sku)
                .query(Integer.class).single()).isEqualTo(2);
        assertThat(jdbc.sql("select count(*) from inbox_event where event_id = :id and consumer = 'reserve-stock'")
                .param("id", eventId).query(Long.class).single()).isEqualTo(1);
    }

    @Test
    void sendsAnUnreadableRecordToTheDeadLetterTopic() {
        try (var consumer = consumers.createConsumer("dead-letters-test", null)) {
            consumer.subscribe(List.of(Destinations.ORDER_EVENTS_DEAD_LETTERS));
            kafka.send(Destinations.ORDER_EVENTS, "some-key", "not an envelope");

            await().atMost(Duration.ofSeconds(30)).untilAsserted(() -> {
                var dead = consumer.poll(Duration.ofMillis(500));
                assertThat(dead).extracting(ConsumerRecord::value).contains("not an envelope");
            });
        }
    }

    @Test
    void waitsForADatabaseThatCannotBeReached() {
        var unreachable = new CannotCreateTransactionException("No connection");
        // One failure more than the attempts an event gets.
        willThrow(unreachable, unreachable, unreachable, unreachable).willCallRealMethod()
                .given(transaction).executeWithoutResult(any());
        var orderId = UUID.randomUUID();

        send(orderId, orderPlaced(UUID.randomUUID().toString(), orderId, "MUG-" + UUID.randomUUID(), 1));

        await().atMost(Duration.ofSeconds(30)).until(() -> "REJECTED".equals(outcomeOf(orderId)));
    }

    private void send(UUID orderId, String body) {
        kafka.send(Destinations.ORDER_EVENTS, orderId.toString(), body);
    }

    private String outcomeOf(UUID orderId) {
        return jdbc.sql("select outcome from stock_reservation where order_id = :id").param("id", orderId)
                .query(String.class).optional().orElse(null);
    }

    private static String orderPlaced(String eventId, UUID orderId, String sku, int quantity) {
        return """
                {"specversion": "1.0", "id": "%s", "source": "/orders-service", "type": "%s",
                 "subject": "%s", "time": "2026-11-25T10:00:00Z", "datacontenttype": "application/json",
                 "data": {"orderId": "%s", "customerId": "%s", "totalCents": 2400, "placedAt": "2026-11-25T10:00:00Z",
                          "lines": [{"sku": "%s", "quantity": %d, "unitPriceCents": 1200}]}}
                """.formatted(eventId, ORDER_PLACED, orderId, orderId, UUID.randomUUID(), sku, quantity);
    }
}
