package io.github.corobo.shop.orders.infrastructure.adapter.out.persistence;

import io.github.corobo.shop.orders.domain.OrderStatus;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

interface OrderJpaRepository extends JpaRepository<OrderEntity, UUID> {

    List<OrderEntity> findByStatusAndPlacedAtLessThanEqual(OrderStatus status, Instant placedAt);
}
