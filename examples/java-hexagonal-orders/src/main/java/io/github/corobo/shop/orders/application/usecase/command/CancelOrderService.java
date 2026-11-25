package io.github.corobo.shop.orders.application.usecase.command;

import io.github.corobo.shop.orders.application.port.in.command.CancelOrderCommand;
import io.github.corobo.shop.orders.application.port.in.command.CancelOrderUseCase;
import io.github.corobo.shop.orders.application.port.out.OrderRepository;
import io.github.corobo.shop.orders.domain.CancellationReason;
import io.github.corobo.shop.orders.domain.OrderNotFoundException;
import java.time.Clock;

/**
 * Cancels an order at the customer's request.
 */
public class CancelOrderService implements CancelOrderUseCase {

    private final OrderRepository orders;
    private final Clock clock;

    public CancelOrderService(OrderRepository orders, Clock clock) {
        this.orders = orders;
        this.clock = clock;
    }

    @Override
    public void cancel(CancelOrderCommand command) {
        var order = orders.findById(command.orderId())
                .orElseThrow(() -> new OrderNotFoundException(command.orderId()));
        order.cancel(CancellationReason.CUSTOMER_REQUEST, clock.instant());
        orders.save(order);
    }
}
