package io.github.corobo.shop.orders.infrastructure.adapter.out.persistence;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import io.github.corobo.shop.orders.domain.OrderStatus;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Stored state of an order. Mapped to and from the aggregate by {@link OrderPersistenceAdapter}.
 */
@Entity
@Table(name = "customer_order")
class OrderEntity {

    @Id
    private UUID id;

    @Column(name = "customer_id")
    private UUID customerId;

    @Enumerated(EnumType.STRING)
    private OrderStatus status;

    @Column(name = "total_cents")
    private long totalCents;

    @Column(name = "placed_at")
    private Instant placedAt;

    @ElementCollection
    @CollectionTable(name = "order_line", joinColumns = @JoinColumn(name = "order_id"))
    @OrderColumn(name = "line_number")
    private List<OrderLineEmbeddable> lines = new ArrayList<>();

    public OrderEntity() {
        // for JPA
    }

    UUID getId() {
        return id;
    }

    void setId(UUID id) {
        this.id = id;
    }

    UUID getCustomerId() {
        return customerId;
    }

    void setCustomerId(UUID customerId) {
        this.customerId = customerId;
    }

    OrderStatus getStatus() {
        return status;
    }

    void setStatus(OrderStatus status) {
        this.status = status;
    }

    long getTotalCents() {
        return totalCents;
    }

    void setTotalCents(long totalCents) {
        this.totalCents = totalCents;
    }

    Instant getPlacedAt() {
        return placedAt;
    }

    void setPlacedAt(Instant placedAt) {
        this.placedAt = placedAt;
    }

    List<OrderLineEmbeddable> getLines() {
        return lines;
    }

    void replaceLines(List<OrderLineEmbeddable> newLines) {
        lines.clear();
        lines.addAll(newLines);
    }
}
