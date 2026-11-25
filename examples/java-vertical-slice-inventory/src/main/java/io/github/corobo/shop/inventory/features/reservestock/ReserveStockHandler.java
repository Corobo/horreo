package io.github.corobo.shop.inventory.features.reservestock;

import io.github.corobo.shop.inventory.features.reservestock.StockReservation.Outcome;
import io.github.corobo.shop.inventory.shared.stock.StockItem;
import io.github.corobo.shop.inventory.shared.stock.StockItemRepository;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Reserves the stock an order needs, all or nothing, and records the outcome.
 */
@Component
class ReserveStockHandler {

    private final StockItemRepository items;
    private final StockReservationRepository reservations;

    ReserveStockHandler(StockItemRepository items, StockReservationRepository reservations) {
        this.items = items;
        this.reservations = reservations;
    }

    @Transactional
    Outcome reserve(UUID orderId, Map<String, Integer> quantitiesBySku) {
        var outcome = reserveAll(quantitiesBySku) ? Outcome.RESERVED : Outcome.REJECTED;
        reservations.save(new StockReservation(orderId, outcome, Instant.now()));
        return outcome;
    }

    private boolean reserveAll(Map<String, Integer> quantitiesBySku) {
        var changed = new ArrayList<StockItem>();
        for (var entry : quantitiesBySku.entrySet()) {
            var item = items.findById(entry.getKey());
            if (item.isEmpty() || !item.get().canReserve(entry.getValue())) {
                return false;
            }
            changed.add(item.get());
        }
        changed.forEach(item -> item.reserve(quantitiesBySku.get(item.getSku())));
        items.saveAll(changed);
        return true;
    }
}
