package io.github.corobo.shop.shipping.infrastructure.adapter.in.messaging;

import io.github.corobo.shop.shipping.infrastructure.adapter.messaging.EventEnvelope;
import java.sql.Timestamp;
import java.time.Instant;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Remembers which events each consumer has processed. Recording an event joins the transaction of the work it
 * triggers, so an event counts as processed if and only if its work is committed.
 */
@Component
class Inbox {

    private final JdbcClient jdbc;

    Inbox(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * Records the event for the consumer and says whether this is its first delivery.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    boolean firstDelivery(String consumer, EventEnvelope envelope) {
        return jdbc.sql("""
                insert into inbox_event (event_id, consumer, type, received_at)
                values (:eventId, :consumer, :type, :receivedAt)
                on conflict do nothing
                """)
                .param("eventId", envelope.id())
                .param("consumer", consumer)
                .param("type", envelope.type())
                .param("receivedAt", Timestamp.from(Instant.now()))
                .update() == 1;
    }
}
