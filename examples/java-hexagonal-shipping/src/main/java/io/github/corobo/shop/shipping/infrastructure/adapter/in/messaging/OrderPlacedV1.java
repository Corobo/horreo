package io.github.corobo.shop.shipping.infrastructure.adapter.in.messaging;

import com.fasterxml.jackson.annotation.JsonSetter;
import com.fasterxml.jackson.annotation.Nulls;
import java.util.UUID;

/**
 * The fields of {@code io.github.corobo.shop.orders.order-placed.v1} this service reads.
 */
record OrderPlacedV1(@JsonSetter(nulls = Nulls.FAIL) UUID orderId, @JsonSetter(nulls = Nulls.FAIL) UUID customerId,
        long totalCents) {
}
