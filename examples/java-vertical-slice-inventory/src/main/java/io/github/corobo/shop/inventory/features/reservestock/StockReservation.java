package io.github.corobo.shop.inventory.features.reservestock;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/**
 * The outcome of trying to reserve the stock of one order.
 */
@Entity
@Table(name = "stock_reservation")
class StockReservation {

    enum Outcome { RESERVED, REJECTED }

    @Id
    private UUID orderId;

    @Enumerated(EnumType.STRING)
    private Outcome outcome;

    private Instant decidedAt;

    protected StockReservation() {
        // for JPA
    }

    StockReservation(UUID orderId, Outcome outcome, Instant decidedAt) {
        this.orderId = orderId;
        this.outcome = outcome;
        this.decidedAt = decidedAt;
    }

    UUID getOrderId() {
        return orderId;
    }

    Outcome getOutcome() {
        return outcome;
    }

    Instant getDecidedAt() {
        return decidedAt;
    }
}
