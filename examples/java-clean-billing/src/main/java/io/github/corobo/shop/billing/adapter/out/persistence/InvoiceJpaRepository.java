package io.github.corobo.shop.billing.adapter.out.persistence;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

interface InvoiceJpaRepository extends JpaRepository<InvoiceEntity, UUID> {
}
