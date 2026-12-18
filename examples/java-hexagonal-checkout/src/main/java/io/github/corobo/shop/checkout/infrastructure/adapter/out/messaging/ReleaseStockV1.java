package io.github.corobo.shop.checkout.infrastructure.adapter.out.messaging;

import io.github.corobo.shop.checkout.domain.ReleaseStock;
import java.util.UUID;

/**
 * Payload of {@code io.github.corobo.shop.inventory.release-stock.v1}.
 */
record ReleaseStockV1(UUID checkoutId) {

    static ReleaseStockV1 from(ReleaseStock command) {
        return new ReleaseStockV1(command.checkoutId().value());
    }
}
