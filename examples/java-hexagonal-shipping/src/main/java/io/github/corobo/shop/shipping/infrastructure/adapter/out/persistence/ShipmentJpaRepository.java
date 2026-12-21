package io.github.corobo.shop.shipping.infrastructure.adapter.out.persistence;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

interface ShipmentJpaRepository extends JpaRepository<ShipmentEntity, UUID> {

    Optional<ShipmentEntity> findByOrderId(UUID orderId);

    /**
     * Inserts the row unless the order already has one, in one statement, and returns how many rows it inserted.
     */
    @Modifying
    @Query(value = """
            insert into shipment (id, order_id, status, prepared_at)
            values (:id, :orderId, :status, :preparedAt)
            on conflict (order_id) do nothing
            """, nativeQuery = true)
    int insertIfAbsent(UUID id, UUID orderId, String status, Instant preparedAt);
}
