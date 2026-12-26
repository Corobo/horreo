package io.github.corobo.shop.checkout.infrastructure.adapter.out.messaging;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Sends pending outbox rows to the broker, oldest first, and deletes the ones published long ago. It stops at the
 * first failure so that events of one aggregate are never sent out of order; the next run retries. It also starts no
 * send late in a run, so that a slow broker does not make it outlast its lock.
 */
@Component
class OutboxRelay {

    private static final Logger log = LoggerFactory.getLogger(OutboxRelay.class);

    /** A run starts no send after this, half of its lock: the last one has the other half to end. */
    private static final Duration MAX_RUN = Duration.ofSeconds(30);

    private final JdbcClient jdbc;
    private final MessageSender sender;
    private final int batchSize;
    private final Duration retention;

    OutboxRelay(JdbcClient jdbc, MessageSender sender, @Value("${outbox.relay.batch-size:100}") int batchSize,
            @Value("${outbox.retention:P7D}") Duration retention) {
        this.jdbc = jdbc;
        this.sender = sender;
        this.batchSize = batchSize;
        this.retention = retention;
    }

    @Scheduled(fixedDelayString = "${outbox.relay.fixed-delay:PT1S}")
    @SchedulerLock(name = "outbox-relay", lockAtMostFor = "PT1M")
    void relay() {
        relay(MAX_RUN);
    }

    void relay(Duration maxRun) {
        var start = System.nanoTime();
        var pending = jdbc.sql("""
                select id, type, subject, destination, payload from outbox_event
                where published_at is null order by position limit :limit
                """)
                .param("limit", batchSize)
                .query(OutboxMessage.class)
                .list();
        for (var message : pending) {
            if (System.nanoTime() - start >= maxRun.toNanos()) {
                return; // the next run goes on
            }
            try {
                sender.send(message);
            } catch (Exception exception) {
                if (exception instanceof InterruptedException) {
                    Thread.currentThread().interrupt();
                }
                log.warn("Could not publish outbox event {} ({}); it will be retried, and the later ones wait for it",
                        message.id(), message.type(), exception);
                return;
            }
            jdbc.sql("update outbox_event set published_at = :now where id = :id")
                    .param("now", Timestamp.from(Instant.now()))
                    .param("id", message.id())
                    .update();
        }
    }

    @Scheduled(fixedDelayString = "${outbox.purge.fixed-delay:PT1H}")
    @SchedulerLock(name = "outbox-purge", lockAtMostFor = "PT10M")
    void purge() {
        jdbc.sql("delete from outbox_event where published_at < :limit")
                .param("limit", Timestamp.from(Instant.now().minus(retention)))
                .update();
    }
}
