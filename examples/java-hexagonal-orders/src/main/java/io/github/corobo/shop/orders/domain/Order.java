package io.github.corobo.shop.orders.domain;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Aggregate root: an order placed by a customer. It enforces its own rules and records what happened as events.
 */
public final class Order {

    private final OrderId id;
    private final CustomerId customerId;
    private final List<OrderLine> lines;
    private final Instant placedAt;
    private OrderStatus status;
    private final List<OrderEvent> events = new ArrayList<>();

    private Order(OrderId id, CustomerId customerId, List<OrderLine> lines, Instant placedAt, OrderStatus status) {
        this.id = Objects.requireNonNull(id, "id");
        this.customerId = Objects.requireNonNull(customerId, "customerId");
        this.lines = List.copyOf(lines);
        this.placedAt = Objects.requireNonNull(placedAt, "placedAt");
        this.status = Objects.requireNonNull(status, "status");
    }

    /**
     * Places a new order. It records an {@link OrderPlaced} event.
     */
    public static Order place(OrderId id, CustomerId customerId, List<OrderLine> lines, Instant now) {
        if (lines == null || lines.isEmpty()) {
            throw new IllegalArgumentException("An order needs at least one line");
        }
        var order = new Order(id, customerId, lines, now, OrderStatus.PENDING);
        order.events.add(new OrderPlaced(id, customerId, order.lines, order.totalCents(), now));
        return order;
    }

    /**
     * Rebuilds an order from stored state. No rule is checked again and no event is recorded.
     */
    public static Order restore(OrderId id, CustomerId customerId, List<OrderLine> lines, Instant placedAt,
            OrderStatus status) {
        return new Order(id, customerId, lines, placedAt, status);
    }

    public void cancel(CancellationReason reason, Instant now) {
        if (status == OrderStatus.CANCELLED) {
            throw new OrderAlreadyCancelledException(id);
        }
        status = OrderStatus.CANCELLED;
        events.add(new OrderCancelled(id, reason, now));
    }

    /**
     * Whether the order is still pending after its payment window.
     */
    public boolean paymentWindowExpired(Duration paymentWindow, Instant now) {
        return status == OrderStatus.PENDING && !placedAt.plus(paymentWindow).isAfter(now);
    }

    /**
     * Returns the events recorded since the last call and forgets them.
     */
    public List<OrderEvent> pullEvents() {
        var pulled = List.copyOf(events);
        events.clear();
        return pulled;
    }

    public long totalCents() {
        return lines.stream().mapToLong(OrderLine::totalCents).reduce(0, Math::addExact);
    }

    public OrderId id() {
        return id;
    }

    public CustomerId customerId() {
        return customerId;
    }

    public List<OrderLine> lines() {
        return lines;
    }

    public Instant placedAt() {
        return placedAt;
    }

    public OrderStatus status() {
        return status;
    }
}
