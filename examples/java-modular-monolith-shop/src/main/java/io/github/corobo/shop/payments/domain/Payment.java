package io.github.corobo.shop.payments.domain;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * The money owed for one order.
 */
public final class Payment {

    private final UUID orderId;
    private final long amountCents;
    private final Instant requestedAt;

    private Payment(UUID orderId, long amountCents, Instant requestedAt) {
        this.orderId = Objects.requireNonNull(orderId, "orderId");
        this.requestedAt = Objects.requireNonNull(requestedAt, "requestedAt");
        this.amountCents = amountCents;
    }

    public static Payment request(UUID orderId, long amountCents, Instant now) {
        if (amountCents < 0) {
            throw new InvalidValueException("amountCents must not be negative");
        }
        return new Payment(orderId, amountCents, now);
    }

    /**
     * Rebuilds a payment from stored state. No rule is checked again.
     */
    public static Payment restore(UUID orderId, long amountCents, Instant requestedAt) {
        return new Payment(orderId, amountCents, requestedAt);
    }

    public UUID orderId() {
        return orderId;
    }

    public long amountCents() {
        return amountCents;
    }

    public Instant requestedAt() {
        return requestedAt;
    }
}
