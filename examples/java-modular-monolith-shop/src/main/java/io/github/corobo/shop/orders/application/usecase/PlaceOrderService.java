package io.github.corobo.shop.orders.application.usecase;

import io.github.corobo.shop.orders.application.port.in.PlaceOrderCommand;
import io.github.corobo.shop.orders.application.port.in.PlaceOrderUseCase;
import io.github.corobo.shop.orders.application.port.out.OrderEvents;
import io.github.corobo.shop.orders.application.port.out.OrderRepository;
import io.github.corobo.shop.orders.application.port.out.StockReservations;
import io.github.corobo.shop.orders.domain.Order;
import io.github.corobo.shop.orders.domain.OrderId;
import io.github.corobo.shop.orders.domain.OutOfStockException;
import java.time.Clock;

public class PlaceOrderService implements PlaceOrderUseCase {

    private final OrderRepository orders;
    private final StockReservations stock;
    private final OrderEvents events;
    private final Clock clock;

    public PlaceOrderService(OrderRepository orders, StockReservations stock, OrderEvents events, Clock clock) {
        this.orders = orders;
        this.stock = stock;
        this.events = events;
        this.clock = clock;
    }

    @Override
    public OrderId place(PlaceOrderCommand command) {
        var order = Order.place(OrderId.newId(), command.customerId(), command.lines(), clock.instant());
        if (!stock.reserveFor(order)) {
            throw new OutOfStockException();
        }
        orders.save(order);
        events.placed(order);
        return order.id();
    }
}
