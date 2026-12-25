package io.github.corobo.shop.checkout;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import io.github.corobo.shop.checkout.application.port.in.command.PlaceCheckoutCommand;
import io.github.corobo.shop.checkout.application.port.in.command.PlaceCheckoutUseCase;
import io.github.corobo.shop.checkout.domain.CheckoutId;
import io.github.corobo.shop.checkout.domain.CheckoutLine;
import io.github.corobo.shop.checkout.domain.Money;
import io.github.corobo.shop.checkout.infrastructure.adapter.messaging.Destinations;
import io.github.corobo.shop.checkout.infrastructure.adapter.messaging.EventEnvelope;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.apache.kafka.clients.consumer.Consumer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.kafka.core.ConsumerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import tools.jackson.databind.json.JsonMapper;

/**
 * Runs the fulfilment saga through Kafka: the placed checkout starts it, and the test plays the inventory and payment
 * services by reading their command topics and publishing their replies.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class CheckoutFulfilmentIntegrationTest {

    private static final String RESERVE_STOCK = "io.github.corobo.shop.inventory.reserve-stock.v1";
    private static final String CHARGE_PAYMENT = "io.github.corobo.shop.payments.charge-payment.v1";
    private static final String RELEASE_STOCK = "io.github.corobo.shop.inventory.release-stock.v1";

    @Autowired
    PlaceCheckoutUseCase placeCheckout;

    @Autowired
    KafkaTemplate<String, String> kafka;

    @Autowired
    ConsumerFactory<String, String> consumers;

    @Autowired
    JsonMapper json;

    @Autowired
    JdbcClient jdbc;

    @Test
    void aDeclinedPaymentReleasesTheStockAndCancelsTheCheckoutOnce() throws Exception {
        try (var commands = consumers.createConsumer("fulfilment-test-declined", null)) {
            commands.subscribe(List.of(Destinations.STOCK_COMMANDS, Destinations.PAYMENT_COMMANDS));
            var id = place();
            var received = new ArrayList<EventEnvelope>();

            awaitCommands(commands, id, received, RESERVE_STOCK);
            reply(Destinations.STOCK_EVENTS, "io.github.corobo.shop.inventory.stock-reserved.v1", id);
            awaitCommands(commands, id, received, RESERVE_STOCK, CHARGE_PAYMENT);
            assertThat(received.get(1).data().get("amountMinor").asLong()).isEqualTo(2400);
            assertThat(received.get(1).data().get("currency").asString()).isEqualTo("EUR");

            reply(Destinations.PAYMENT_EVENTS, "io.github.corobo.shop.payments.payment-declined.v1", id);
            awaitCommands(commands, id, received, RESERVE_STOCK, CHARGE_PAYMENT, RELEASE_STOCK);
            await().atMost(Duration.ofSeconds(30)).untilAsserted(() -> assertThat(cancellationReason(id))
                    .isEqualTo("Payment declined"));

            // A second decline, a new message with the same meaning, is processed and changes nothing.
            var again = reply(Destinations.PAYMENT_EVENTS, "io.github.corobo.shop.payments.payment-declined.v1", id);
            await().atMost(Duration.ofSeconds(30)).until(() -> inboxRowsOf(again) == 1);
            poll(commands, id, received);
            assertThat(received).hasSize(3);
            assertThat(storedEventTypes(id)).containsExactly("CheckoutPlaced", "CheckoutCancelled");
        }
    }

    @Test
    void unavailableStockCancelsTheCheckoutWithoutCharging() throws Exception {
        try (var commands = consumers.createConsumer("fulfilment-test-unavailable", null)) {
            commands.subscribe(List.of(Destinations.STOCK_COMMANDS, Destinations.PAYMENT_COMMANDS));
            var id = place();
            var received = new ArrayList<EventEnvelope>();

            awaitCommands(commands, id, received, RESERVE_STOCK);
            reply(Destinations.STOCK_EVENTS, "io.github.corobo.shop.inventory.stock-unavailable.v1", id);

            await().atMost(Duration.ofSeconds(30)).untilAsserted(() -> assertThat(cancellationReason(id))
                    .isEqualTo("Stock unavailable"));
            poll(commands, id, received);
            assertThat(received).extracting(EventEnvelope::type).containsExactly(RESERVE_STOCK);
        }
    }

    @Test
    void aChargedPaymentCompletesTheFulfilment() throws Exception {
        try (var commands = consumers.createConsumer("fulfilment-test-charged", null)) {
            commands.subscribe(List.of(Destinations.STOCK_COMMANDS, Destinations.PAYMENT_COMMANDS));
            var id = place();
            var received = new ArrayList<EventEnvelope>();

            awaitCommands(commands, id, received, RESERVE_STOCK);
            reply(Destinations.STOCK_EVENTS, "io.github.corobo.shop.inventory.stock-reserved.v1", id);
            awaitCommands(commands, id, received, RESERVE_STOCK, CHARGE_PAYMENT);
            reply(Destinations.PAYMENT_EVENTS, "io.github.corobo.shop.payments.payment-charged.v1", id);

            await().atMost(Duration.ofSeconds(30)).until(() -> "COMPLETED".equals(stepOf(id)));
            assertThat(cancellationReason(id)).isNull();
        }
    }

    @Test
    void aRedeliveredReplyIsHandledOnce() throws Exception {
        try (var commands = consumers.createConsumer("fulfilment-test-redelivered", null)) {
            commands.subscribe(List.of(Destinations.STOCK_COMMANDS, Destinations.PAYMENT_COMMANDS));
            var id = place();
            var other = place();
            await().atMost(Duration.ofSeconds(30)).until(() -> "RESERVING_STOCK".equals(stepOf(other)));
            var received = new ArrayList<EventEnvelope>();
            awaitCommands(commands, id, received, RESERVE_STOCK);

            var reserved = EventEnvelope.of("/inventory-service", "io.github.corobo.shop.inventory.stock-reserved.v1",
                    UUID.randomUUID().toString(), Instant.now(),
                    json.createObjectNode().put("checkoutId", id.value().toString()));
            send(Destinations.STOCK_EVENTS, id, reserved);
            // The same event id about another checkout: only the inbox can stop it.
            send(Destinations.STOCK_EVENTS, id, new EventEnvelope(reserved.specversion(), reserved.id(),
                    reserved.source(), reserved.type(), reserved.subject(), reserved.time(), reserved.datacontenttype(),
                    json.createObjectNode().put("checkoutId", other.value().toString())));
            // A third event with the same key: once it has been handled, so has the redelivery before it.
            var later = reply(Destinations.STOCK_EVENTS, "io.github.corobo.shop.inventory.stock-reserved.v1", id);
            await().atMost(Duration.ofSeconds(30)).until(() -> inboxRowsOf(later) == 1);

            awaitCommands(commands, id, received, RESERVE_STOCK, CHARGE_PAYMENT);
            assertThat(stepOf(other)).isEqualTo("RESERVING_STOCK");
            assertThat(inboxRowsOf(reserved.id())).isEqualTo(1);
        }
    }

    private CheckoutId place() {
        return placeCheckout.place(new PlaceCheckoutCommand(UUID.randomUUID(),
                List.of(new CheckoutLine(UUID.randomUUID(), 2, new Money(1200, "EUR")))));
    }

    // The checkout view table stands in for a query port, which this service does not have.
    private String cancellationReason(CheckoutId id) {
        return jdbc.sql("select cancellation_reason from checkout where id = :id").param("id", id.value())
                .query(String.class).optional().orElse(null);
    }

    private String stepOf(CheckoutId id) {
        return jdbc.sql("select step from checkout_fulfilment_saga where checkout_id = :id").param("id", id.value())
                .query(String.class).optional().orElse(null);
    }

    private long inboxRowsOf(String eventId) {
        return jdbc.sql("select count(*) from inbox_event where event_id = :id").param("id", eventId)
                .query(Long.class).single();
    }

    private List<String> storedEventTypes(CheckoutId id) {
        return jdbc.sql("select type from stored_event where stream_id = :id order by version")
                .param("id", id.value().toString()).query(String.class).list();
    }

    private String reply(String topic, String type, CheckoutId id) throws Exception {
        // The participant's own aggregate is the subject; the checkout id travels in the payload.
        var envelope = EventEnvelope.of("/test", type, UUID.randomUUID().toString(), Instant.now(),
                json.createObjectNode().put("checkoutId", id.value().toString()));
        send(topic, id, envelope);
        return envelope.id();
    }

    private void send(String topic, CheckoutId id, EventEnvelope envelope) throws Exception {
        kafka.send(topic, id.value().toString(), json.writeValueAsString(envelope)).get();
    }

    private void awaitCommands(Consumer<String, String> consumer, CheckoutId id, List<EventEnvelope> received,
            String... types) {
        await().atMost(Duration.ofSeconds(30)).untilAsserted(() -> {
            poll(consumer, id, received);
            assertThat(received).extracting(EventEnvelope::type).containsExactly(types);
        });
    }

    private void poll(Consumer<String, String> consumer, CheckoutId id, List<EventEnvelope> received) {
        for (var record : consumer.poll(Duration.ofMillis(500))) {
            if (record.key().equals(id.value().toString())) {
                received.add(json.readValue(record.value(), EventEnvelope.class));
            }
        }
    }
}
