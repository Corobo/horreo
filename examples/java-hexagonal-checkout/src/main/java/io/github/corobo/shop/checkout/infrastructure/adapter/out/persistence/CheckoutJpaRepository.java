package io.github.corobo.shop.checkout.infrastructure.adapter.out.persistence;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

interface CheckoutJpaRepository extends JpaRepository<CheckoutEntity, UUID> {
}
