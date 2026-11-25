package io.github.corobo.shop.orders.application.port.in;

import io.github.corobo.shop.orders.domain.OrderLine;
import java.util.List;
import java.util.UUID;

public record PlaceOrderCommand(UUID customerId, List<OrderLine> lines) {
}
