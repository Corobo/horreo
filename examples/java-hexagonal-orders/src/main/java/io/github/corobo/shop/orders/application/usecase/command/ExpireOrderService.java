package io.github.corobo.shop.orders.application.usecase.command;

import io.github.corobo.shop.orders.application.port.in.command.ExpireOrderCommand;
import io.github.corobo.shop.orders.application.port.in.command.ExpireOrderUseCase;
import io.github.corobo.shop.orders.application.port.out.OrderEventPublisher;
import io.github.corobo.shop.orders.application.port.out.OrderRepository;
import io.github.corobo.shop.orders.domain.CancellationReason;
import io.github.corobo.shop.orders.domain.OrderNotFoundException;
import java.time.Clock;
import java.time.Duration;

/**
 * Cancels an order whose payment window has expired. One that is no longer pending is left as it is.
 */
public class ExpireOrderService implements ExpireOrderUseCase {

    private final OrderRepository orders;
    private final OrderEventPublisher events;
    private final Clock clock;
    private final Duration paymentWindow;

    public ExpireOrderService(OrderRepository orders, OrderEventPublisher events, Clock clock,
            Duration paymentWindow) {
        this.orders = orders;
        this.events = events;
        this.clock = clock;
        this.paymentWindow = paymentWindow;
    }

    @Override
    public void expire(ExpireOrderCommand command) {
        var order = orders.findById(command.orderId())
                .orElseThrow(() -> new OrderNotFoundException(command.orderId()));
        var now = clock.instant();
        if (!order.paymentWindowExpired(paymentWindow, now)) {
            return;
        }
        order.cancel(CancellationReason.PAYMENT_WINDOW_EXPIRED, now);
        orders.save(order);
        events.publish(order.pullEvents());
    }
}
