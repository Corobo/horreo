package io.github.corobo.shop.checkout;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.willThrow;

import io.github.corobo.shop.checkout.application.port.in.command.PlaceCheckoutCommand;
import io.github.corobo.shop.checkout.application.port.in.command.PlaceCheckoutUseCase;
import io.github.corobo.shop.checkout.domain.CheckoutLine;
import io.github.corobo.shop.checkout.domain.Money;
import io.github.corobo.shop.checkout.infrastructure.adapter.messaging.Destinations;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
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
 * What happens to a message the fulfilment listener cannot handle: one it cannot read is not retried and ends in the
 * dead-letter topic of its source topic, and a good one waits for the database.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class CheckoutFulfilmentDeadLetterIntegrationTest {

    @Autowired
    KafkaTemplate<String, String> kafka;

    @Autowired
    ConsumerFactory<String, String> consumers;

    @Autowired
    PlaceCheckoutUseCase placeCheckout;

    @Autowired
    JdbcClient jdbc;

    @MockitoSpyBean
    TransactionTemplate transaction;

    @Test
    void deadLettersAnUnreadableMessage() throws Exception {
        var key = UUID.randomUUID().toString();
        try (var deadLetters = consumers.createConsumer("dead-letter-test", null)) {
            deadLetters.subscribe(List.of(Destinations.STOCK_EVENTS + ".checkout.dlt"));

            kafka.send(Destinations.STOCK_EVENTS, key, "not an envelope").get();

            var received = new ArrayList<String>();
            await().atMost(Duration.ofSeconds(30)).untilAsserted(() -> {
                for (var record : deadLetters.poll(Duration.ofMillis(500))) {
                    if (key.equals(record.key())) {
                        received.add(record.value());
                    }
                }
                assertThat(received).containsExactly("not an envelope");
            });
        }
    }

    @Test
    void waitsForADatabaseThatCannotBeReached() {
        var unreachable = new CannotCreateTransactionException("No connection");
        // One failure more than the attempts an event gets.
        willThrow(unreachable, unreachable, unreachable, unreachable).willCallRealMethod()
                .given(transaction).executeWithoutResult(any());

        var id = placeCheckout.place(new PlaceCheckoutCommand(UUID.randomUUID(),
                List.of(new CheckoutLine(UUID.randomUUID(), 2, new Money(1200, "EUR")))));

        await().atMost(Duration.ofSeconds(30)).until(() -> jdbc.sql(
                "select count(*) from checkout_fulfilment_saga where checkout_id = :id").param("id", id.value())
                .query(Long.class).single() == 1);
    }
}
