package io.github.corobo.shop.orders.application.usecase.command;

import io.github.corobo.shop.orders.application.port.in.command.ExpirePendingOrdersUseCase;
import io.github.corobo.shop.orders.application.port.out.OrderEventPublisher;
import io.github.corobo.shop.orders.application.port.out.OrderRepository;
import io.github.corobo.shop.orders.domain.CancellationReason;
import java.time.Clock;
import java.time.Duration;

/**
 * Cancels the pending orders whose payment window has passed.
 */
public class ExpirePendingOrdersService implements ExpirePendingOrdersUseCase {

    private final OrderRepository orders;
    private final OrderEventPublisher events;
    private final Clock clock;
    private final Duration paymentWindow;

    public ExpirePendingOrdersService(OrderRepository orders, OrderEventPublisher events, Clock clock,
            Duration paymentWindow) {
        this.orders = orders;
        this.events = events;
        this.clock = clock;
        this.paymentWindow = paymentWindow;
    }

    @Override
    public void expire() {
        var now = clock.instant();
        for (var order : orders.findPendingPlacedUpTo(now.minus(paymentWindow))) {
            if (order.paymentWindowExpired(paymentWindow, now)) {
                order.cancel(CancellationReason.PAYMENT_WINDOW_EXPIRED, now);
                orders.save(order);
                events.publish(order.pullEvents());
            }
        }
    }
}
