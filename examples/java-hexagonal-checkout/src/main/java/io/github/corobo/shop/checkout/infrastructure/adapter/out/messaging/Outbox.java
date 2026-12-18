package io.github.corobo.shop.checkout.infrastructure.adapter.out.messaging;

import io.github.corobo.shop.checkout.infrastructure.adapter.messaging.EventEnvelope;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

/**
 * Appends events to the outbox table. It must join the transaction that changes the state, so the event is stored
 * if and only if the change is committed.
 */
@Component
public class Outbox {

    private final JdbcClient jdbc;
    private final JsonMapper json;

    Outbox(JdbcClient jdbc, JsonMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void append(String destination, EventEnvelope envelope) {
        jdbc.sql("""
                insert into outbox_event (id, type, subject, destination, payload, created_at)
                values (:id, :type, :subject, :destination, :payload, :createdAt)
                """)
                .param("id", UUID.fromString(envelope.id()))
                .param("type", envelope.type())
                .param("subject", envelope.subject())
                .param("destination", destination)
                .param("payload", json.writeValueAsString(envelope))
                .param("createdAt", Timestamp.from(Instant.now()))
                .update();
    }
}
