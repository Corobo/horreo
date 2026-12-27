package io.github.corobo.shop.inventory.features.reservestock;

import com.fasterxml.jackson.annotation.JsonSetter;
import com.fasterxml.jackson.annotation.Nulls;
import java.util.List;
import java.util.UUID;

/**
 * What this feature reads from the payload of {@code io.github.corobo.shop.orders.order-placed.v1}.
 */
record OrderPlacedV1(@JsonSetter(nulls = Nulls.FAIL) UUID orderId, @JsonSetter(nulls = Nulls.FAIL) List<Line> lines) {

    record Line(@JsonSetter(nulls = Nulls.FAIL) String sku, int quantity) {
    }
}
