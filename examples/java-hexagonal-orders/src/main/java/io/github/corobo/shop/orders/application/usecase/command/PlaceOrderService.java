package io.github.corobo.shop.orders.application.usecase.command;

import io.github.corobo.shop.orders.application.port.in.command.PlaceOrderCommand;
import io.github.corobo.shop.orders.application.port.in.command.PlaceOrderUseCase;
import io.github.corobo.shop.orders.application.port.out.OrderEventPublisher;
import io.github.corobo.shop.orders.application.port.out.OrderRepository;
import io.github.corobo.shop.orders.domain.Order;
import io.github.corobo.shop.orders.domain.OrderId;
import java.time.Clock;

/**
 * Places an order and stores it.
 */
public class PlaceOrderService implements PlaceOrderUseCase {

    private final OrderRepository orders;
    private final OrderEventPublisher events;
    private final Clock clock;

    public PlaceOrderService(OrderRepository orders, OrderEventPublisher events, Clock clock) {
        this.orders = orders;
        this.events = events;
        this.clock = clock;
    }

    @Override
    public OrderId place(PlaceOrderCommand command) {
        var order = Order.place(OrderId.newId(), command.customerId(), command.lines(), clock.instant());
        orders.save(order);
        events.publish(order.pullEvents());
        return order.id();
    }
}
