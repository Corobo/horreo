package io.github.corobo.shop.shipping.infrastructure.adapter.in.messaging;

import com.fasterxml.jackson.annotation.JsonSetter;
import com.fasterxml.jackson.annotation.Nulls;
import java.util.UUID;

/**
 * The fields of {@code io.github.corobo.shop.orders.order-cancelled.v1} this service reads.
 */
record OrderCancelledV1(@JsonSetter(nulls = Nulls.FAIL) UUID orderId) {
}
