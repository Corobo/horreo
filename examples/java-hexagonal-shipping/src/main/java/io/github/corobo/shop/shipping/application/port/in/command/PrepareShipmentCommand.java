package io.github.corobo.shop.shipping.application.port.in.command;

import io.github.corobo.shop.shipping.domain.OrderId;

/**
 * Input of {@link PrepareShipmentUseCase}.
 */
public record PrepareShipmentCommand(OrderId orderId) {
}
