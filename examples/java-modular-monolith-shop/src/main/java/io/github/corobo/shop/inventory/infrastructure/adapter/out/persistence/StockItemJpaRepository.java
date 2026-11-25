package io.github.corobo.shop.inventory.infrastructure.adapter.out.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

interface StockItemJpaRepository extends JpaRepository<StockItemEntity, String> {
}
