package io.github.corobo.shop.checkout;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import io.github.corobo.shop.checkout.infrastructure.adapter.messaging.Destinations;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.kafka.core.ConsumerFactory;
import org.springframework.kafka.core.KafkaTemplate;

/**
 * A message the fulfilment listener cannot read is not retried: it ends in the dead-letter topic of its source topic.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class CheckoutFulfilmentDeadLetterIntegrationTest {

    @Autowired
    KafkaTemplate<String, String> kafka;

    @Autowired
    ConsumerFactory<String, String> consumers;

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
}
