package io.github.corobo.shop.orders.application.port.in.command;

import io.github.corobo.shop.orders.domain.OrderId;

/**
 * Input of {@link CancelOrderUseCase}.
 */
public record CancelOrderCommand(OrderId orderId) {
}
