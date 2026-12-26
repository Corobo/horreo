package io.github.corobo.shop.checkout.infrastructure.adapter.out.messaging;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.corobo.shop.checkout.TestcontainersConfiguration;
import io.github.corobo.shop.checkout.infrastructure.adapter.messaging.EventEnvelope;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.json.JsonMapper;

/**
 * An event is stored if and only if the change that produced it is, and a run of the relay ends in time.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class OutboxIntegrationTest {

    @Autowired
    Outbox outbox;

    @Autowired
    TransactionTemplate transaction;

    @Autowired
    JdbcClient jdbc;

    @Autowired
    JsonMapper json;

    @Test
    void keepsNoEventOfATransactionThatIsRolledBack() {
        var envelope = EventEnvelope.of("/checkout-service", "outbox-test.v1", "some-id", Instant.now(),
                json.createObjectNode());

        transaction.executeWithoutResult(status -> {
            outbox.append("outbox-test", envelope);
            assertThat(rowsOf(envelope)).isEqualTo(1);
            status.setRollbackOnly();
        });

        assertThat(rowsOf(envelope)).isZero();
    }

    @Test
    void startsNoSendOnceTheTimeOfARunHasPassed() {
        var sent = new ArrayList<OutboxMessage>();
        var relay = new OutboxRelay(jdbc, message -> {
            sent.add(message);
            Thread.sleep(1_100);
        }, 100, Duration.ofDays(7));

        transaction.executeWithoutResult(status -> {
            for (var i = 0; i < 3; i++) {
                outbox.append("outbox-test", EventEnvelope.of("/checkout-service", "outbox-test.v1", "some-id",
                        Instant.now(), json.createObjectNode()));
            }
            relay.relay(Duration.ofSeconds(1));
            status.setRollbackOnly(); // the relay of the application never sees these rows
        });

        assertThat(sent).hasSize(1);
    }

    private long rowsOf(EventEnvelope envelope) {
        return jdbc.sql("select count(*) from outbox_event where id = :id::uuid").param("id", envelope.id())
                .query(Long.class).single();
    }
}
