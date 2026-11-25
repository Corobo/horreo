package io.github.corobo.shop.orders.application.port.in.command;

import io.github.corobo.shop.orders.domain.CustomerId;
import io.github.corobo.shop.orders.domain.OrderLine;
import java.util.List;

/**
 * Input of {@link PlaceOrderUseCase}.
 */
public record PlaceOrderCommand(CustomerId customerId, List<OrderLine> lines) {

    public PlaceOrderCommand {
        lines = List.copyOf(lines);
    }
}
