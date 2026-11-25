package io.github.corobo.shop.orders.application.usecase.command;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.corobo.shop.orders.application.InMemoryOrderRepository;
import io.github.corobo.shop.orders.application.RecordingOrderEventPublisher;
import io.github.corobo.shop.orders.application.port.in.command.CancelOrderCommand;
import io.github.corobo.shop.orders.domain.CustomerId;
import io.github.corobo.shop.orders.domain.OrderCancelled;
import io.github.corobo.shop.orders.domain.Order;
import io.github.corobo.shop.orders.domain.OrderId;
import io.github.corobo.shop.orders.domain.OrderLine;
import io.github.corobo.shop.orders.domain.OrderNotFoundException;
import io.github.corobo.shop.orders.domain.OrderStatus;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class CancelOrderServiceTest {

    private final InMemoryOrderRepository orders = new InMemoryOrderRepository();
    private final RecordingOrderEventPublisher events = new RecordingOrderEventPublisher();
    private final Clock clock = Clock.fixed(Instant.parse("2026-11-25T10:00:00Z"), ZoneOffset.UTC);
    private final CancelOrderService service = new CancelOrderService(orders, events, clock);

    @Test
    void cancelsAnExistingOrder() {
        var order = Order.place(OrderId.newId(), new CustomerId(UUID.randomUUID()),
                List.of(new OrderLine("MUG-1", 1, 1200)), clock.instant());
        orders.save(order);
        order.pullEvents();

        service.cancel(new CancelOrderCommand(order.id()));

        assertThat(orders.findById(order.id())).get().extracting(Order::status).isEqualTo(OrderStatus.CANCELLED);
        assertThat(events.published()).singleElement().isInstanceOf(OrderCancelled.class);
    }

    @Test
    void failsForAnUnknownOrder() {
        assertThatThrownBy(() -> service.cancel(new CancelOrderCommand(OrderId.newId())))
                .isInstanceOf(OrderNotFoundException.class);
    }
}
