package io.github.corobo.shop.checkout.infrastructure.adapter.out.eventstore;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Appends events to a stream and reads a stream back. Events are never changed or deleted.
 *
 * <p>A stream is one aggregate instance, named by its type and its id. Appending says which version the stream must
 * still have; if another transaction appended first, the append fails with an {@link OptimisticLockingFailureException}
 * and nothing is stored.
 */
@Component
public class EventStore {

    private final JdbcClient jdbc;

    EventStore(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void append(String streamType, String streamId, long expectedVersion, List<StoredEvent> events) {
        var version = expectedVersion;
        try {
            for (var event : events) {
                version++;
                jdbc.sql("""
                        insert into stored_event (stream_type, stream_id, version, type, payload, occurred_at, stored_at)
                        values (:streamType, :streamId, :version, :type, cast(:payload as jsonb), :occurredAt, :storedAt)
                        """)
                        .param("streamType", streamType)
                        .param("streamId", streamId)
                        .param("version", version)
                        .param("type", event.type())
                        .param("payload", event.payload())
                        .param("occurredAt", Timestamp.from(event.occurredAt()))
                        .param("storedAt", Timestamp.from(Instant.now()))
                        .update();
            }
        } catch (DuplicateKeyException conflict) {
            throw new OptimisticLockingFailureException("%s %s was changed by another transaction after version %d"
                    .formatted(streamType, streamId, expectedVersion), conflict);
        }
    }

    public List<StoredEvent> load(String streamType, String streamId) {
        return jdbc.sql("""
                select type, payload, occurred_at from stored_event
                where stream_type = :streamType and stream_id = :streamId
                order by version
                """)
                .param("streamType", streamType)
                .param("streamId", streamId)
                .query((row, number) -> new StoredEvent(row.getString("type"), row.getString("payload"),
                        row.getTimestamp("occurred_at").toInstant()))
                .list();
    }
}
