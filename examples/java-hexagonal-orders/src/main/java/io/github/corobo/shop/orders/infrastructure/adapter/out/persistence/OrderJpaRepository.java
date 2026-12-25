package io.github.corobo.shop.orders.infrastructure.adapter.out.persistence;

import io.github.corobo.shop.orders.domain.OrderStatus;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

interface OrderJpaRepository extends JpaRepository<OrderEntity, UUID> {

    @Query("select o.id from OrderEntity o where o.status = :status and o.placedAt <= :placedAt order by o.placedAt, o.id")
    List<UUID> findIdsByStatusPlacedUpTo(OrderStatus status, Instant placedAt);
}
