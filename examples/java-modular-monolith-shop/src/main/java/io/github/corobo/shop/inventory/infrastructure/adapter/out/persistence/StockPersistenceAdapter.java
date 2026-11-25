package io.github.corobo.shop.inventory.infrastructure.adapter.out.persistence;

import io.github.corobo.shop.inventory.application.port.out.StockRepository;
import io.github.corobo.shop.inventory.domain.StockItem;
import java.util.Optional;
import org.springframework.stereotype.Component;

@Component
class StockPersistenceAdapter implements StockRepository {

    private final StockItemJpaRepository items;

    StockPersistenceAdapter(StockItemJpaRepository items) {
        this.items = items;
    }

    @Override
    public Optional<StockItem> findBySku(String sku) {
        return items.findById(sku)
                .map(entity -> StockItem.restore(entity.getSku(), entity.getOnHand(), entity.getReserved()));
    }

    @Override
    public void save(StockItem item) {
        var entity = items.findById(item.sku()).orElseGet(StockItemEntity::new);
        entity.setSku(item.sku());
        entity.setOnHand(item.onHand());
        entity.setReserved(item.reserved());
        items.save(entity);
    }
}
