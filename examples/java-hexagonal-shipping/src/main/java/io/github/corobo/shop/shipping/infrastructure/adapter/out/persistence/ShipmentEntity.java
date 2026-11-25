package io.github.corobo.shop.shipping.infrastructure.adapter.out.persistence;

import io.github.corobo.shop.shipping.domain.ShipmentStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/**
 * Stored state of a shipment. Mapped to and from the aggregate by {@link ShipmentPersistenceAdapter}.
 */
@Entity
@Table(name = "shipment")
class ShipmentEntity {

    @Id
    private UUID id;

    @Column(name = "order_id")
    private UUID orderId;

    @Enumerated(EnumType.STRING)
    private ShipmentStatus status;

    @Column(name = "prepared_at")
    private Instant preparedAt;

    public ShipmentEntity() {
        // for JPA
    }

    UUID getId() {
        return id;
    }

    void setId(UUID id) {
        this.id = id;
    }

    UUID getOrderId() {
        return orderId;
    }

    void setOrderId(UUID orderId) {
        this.orderId = orderId;
    }

    ShipmentStatus getStatus() {
        return status;
    }

    void setStatus(ShipmentStatus status) {
        this.status = status;
    }

    Instant getPreparedAt() {
        return preparedAt;
    }

    void setPreparedAt(Instant preparedAt) {
        this.preparedAt = preparedAt;
    }
}
