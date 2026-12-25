package io.github.corobo.shop.orders;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import io.github.corobo.shop.orders.application.port.in.command.CancelOrderCommand;
import io.github.corobo.shop.orders.application.port.in.command.CancelOrderUseCase;
import io.github.corobo.shop.orders.application.port.in.command.PlaceOrderCommand;
import io.github.corobo.shop.orders.application.port.in.command.PlaceOrderUseCase;
import io.github.corobo.shop.orders.domain.CustomerId;
import io.github.corobo.shop.orders.domain.OrderLine;
import io.github.corobo.shop.orders.infrastructure.adapter.messaging.Destinations;
import io.github.corobo.shop.orders.infrastructure.adapter.messaging.EventEnvelope;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.UUID;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.kafka.core.ConsumerFactory;
import tools.jackson.databind.json.JsonMapper;

/**
 * Changes orders through the inbound ports and reads the resulting events from Kafka: outbox, relay and envelope.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class OrderEventsPublishingIntegrationTest {

    @Autowired
    PlaceOrderUseCase placeOrder;

    @Autowired
    CancelOrderUseCase cancelOrder;

    @Autowired
    ConsumerFactory<String, String> consumers;

    @Autowired
    JsonMapper json;

    @Test
    void publishesTheEventsOfAnOrderInOrderAndInTheEnvelope() {
        try (var consumer = consumers.createConsumer("publishing-test", null, null, fromTheStart())) {
            consumer.subscribe(List.of(Destinations.ORDER_EVENTS));
            var id = placeOrder.place(new PlaceOrderCommand(new CustomerId(UUID.randomUUID()),
                    List.of(new OrderLine("MUG-1", 2, 1200))));
            cancelOrder.cancel(new CancelOrderCommand(id));

            var received = new ArrayList<EventEnvelope>();
            await().atMost(Duration.ofSeconds(30)).untilAsserted(() -> {
                for (ConsumerRecord<String, String> record : consumer.poll(Duration.ofMillis(500))) {
                    if (record.key().equals(id.value().toString())) {
                        received.add(json.readValue(record.value(), EventEnvelope.class));
                    }
                }
                assertThat(received).extracting(EventEnvelope::type).containsExactly(
                        "io.github.corobo.shop.orders.order-placed.v1",
                        "io.github.corobo.shop.orders.order-cancelled.v1");
            });
            var placed = received.getFirst();
            assertThat(placed.specversion()).isEqualTo("1.0");
            assertThat(placed.source()).isEqualTo("/orders-service");
            assertThat(placed.subject()).isEqualTo(id.value().toString());
            assertThat(placed.data().get("totalCents").asLong()).isEqualTo(2400);
        }
    }

    private static Properties fromTheStart() {
        var properties = new Properties();
        properties.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        return properties;
    }
}
