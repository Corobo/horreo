package io.github.corobo.shop.checkout;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import io.github.corobo.shop.checkout.application.port.in.command.CancelCheckoutCommand;
import io.github.corobo.shop.checkout.application.port.in.command.CancelCheckoutUseCase;
import io.github.corobo.shop.checkout.application.port.in.command.PlaceCheckoutCommand;
import io.github.corobo.shop.checkout.application.port.in.command.PlaceCheckoutUseCase;
import io.github.corobo.shop.checkout.domain.CheckoutLine;
import io.github.corobo.shop.checkout.domain.Money;
import io.github.corobo.shop.checkout.infrastructure.adapter.messaging.Destinations;
import io.github.corobo.shop.checkout.infrastructure.adapter.messaging.EventEnvelope;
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

@SpringBootTest
@Import(TestcontainersConfiguration.class)
class CheckoutEventsPublishingIntegrationTest {

    @Autowired
    PlaceCheckoutUseCase placeCheckout;

    @Autowired
    CancelCheckoutUseCase cancelCheckout;

    @Autowired
    ConsumerFactory<String, String> consumers;

    @Autowired
    JsonMapper json;

    @Test
    void publishesCheckoutPlacedThenCheckoutCancelledInTheEnvelope() {
        var product = UUID.randomUUID();
        try (var consumer = consumers.createConsumer("checkout-events-test", null, null, fromTheStart())) {
            consumer.subscribe(List.of(Destinations.CHECKOUT_EVENTS));
            var id = placeCheckout.place(new PlaceCheckoutCommand(UUID.randomUUID(),
                    List.of(new CheckoutLine(product, 2, new Money(1200, "EUR")))));
            cancelCheckout.cancel(new CancelCheckoutCommand(id, "Changed my mind"));

            var received = new ArrayList<EventEnvelope>();
            await().atMost(Duration.ofSeconds(30)).untilAsserted(() -> {
                for (ConsumerRecord<String, String> record : consumer.poll(Duration.ofMillis(500))) {
                    if (record.key().equals(id.value().toString())) {
                        received.add(json.readValue(record.value(), EventEnvelope.class));
                    }
                }
                assertThat(received).extracting(EventEnvelope::type)
                        .containsExactly("io.github.corobo.shop.checkout.checkout-placed.v1",
                                "io.github.corobo.shop.checkout.checkout-cancelled.v1");
            });

            var placed = received.getFirst();
            assertThat(placed.specversion()).isEqualTo("1.0");
            assertThat(placed.source()).isEqualTo("/checkout-service");
            assertThat(placed.subject()).isEqualTo(id.value().toString());
            assertThat(placed.data().get("checkoutId").asString()).isEqualTo(id.value().toString());
            assertThat(placed.data().get("lines").get(0).get("productId").asString()).isEqualTo(product.toString());
            assertThat(placed.data().get("lines").get(0).get("unitPriceMinor").asLong()).isEqualTo(1200);
            assertThat(received.get(1).data().get("reason").asString()).isEqualTo("Changed my mind");
        }
    }

    private static Properties fromTheStart() {
        var properties = new Properties();
        properties.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        return properties;
    }
}
