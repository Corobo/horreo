package io.github.corobo.shop.payments.infrastructure.adapter.out.persistence;

import java.time.Instant;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

interface PaymentJpaRepository extends JpaRepository<PaymentEntity, UUID> {

    /**
     * Inserts the row unless the order already has one, in one statement, and returns how many rows it inserted.
     */
    @Modifying
    @Query(value = """
            insert into payments_payment (order_id, amount_cents, requested_at)
            values (:orderId, :amountCents, :requestedAt)
            on conflict (order_id) do nothing
            """, nativeQuery = true)
    int insertIfAbsent(UUID orderId, long amountCents, Instant requestedAt);
}
