package io.github.corobo.shop.checkout.infrastructure.adapter.out.eventstore;

import java.time.Instant;
import java.util.Objects;

/**
 * One event as the store keeps it: its type name, its JSON payload and when it happened.
 */
public record StoredEvent(String type, String payload, Instant occurredAt) {

    public StoredEvent {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(payload, "payload");
        Objects.requireNonNull(occurredAt, "occurredAt");
    }
}
