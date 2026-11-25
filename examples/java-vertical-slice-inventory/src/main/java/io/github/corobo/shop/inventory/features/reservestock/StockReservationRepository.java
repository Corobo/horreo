package io.github.corobo.shop.inventory.features.reservestock;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

interface StockReservationRepository extends JpaRepository<StockReservation, UUID> {
}
