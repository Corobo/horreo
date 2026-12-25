package io.github.corobo.shop.orders.domain;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * An order placed by a customer. It exists only once its stock has been reserved.
 */
public final class Order {

    private final OrderId id;
    private final UUID customerId;
    private final List<OrderLine> lines;
    private final Instant placedAt;

    private Order(OrderId id, UUID customerId, List<OrderLine> lines, Instant placedAt) {
        this.id = Objects.requireNonNull(id, "id");
        this.customerId = Objects.requireNonNull(customerId, "customerId");
        this.lines = List.copyOf(lines);
        this.placedAt = Objects.requireNonNull(placedAt, "placedAt");
    }

    public static Order place(OrderId id, UUID customerId, List<OrderLine> lines, Instant now) {
        if (lines.isEmpty()) {
            throw new InvalidValueException("an order needs at least one line");
        }
        if (lines.stream().map(OrderLine::sku).distinct().count() != lines.size()) {
            throw new InvalidValueException("an order has one line per sku");
        }
        return new Order(id, customerId, lines, now);
    }

    /**
     * Rebuilds an order from stored state. No rule is checked again.
     */
    public static Order restore(OrderId id, UUID customerId, List<OrderLine> lines, Instant placedAt) {
        return new Order(id, customerId, lines, placedAt);
    }

    public long totalCents() {
        return lines.stream().mapToLong(OrderLine::totalCents).sum();
    }

    public OrderId id() {
        return id;
    }

    public UUID customerId() {
        return customerId;
    }

    public List<OrderLine> lines() {
        return lines;
    }

    public Instant placedAt() {
        return placedAt;
    }
}
