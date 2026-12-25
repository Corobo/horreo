package io.github.corobo.shop.orders.application.usecase.command;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.corobo.shop.orders.application.InMemoryOrderRepository;
import io.github.corobo.shop.orders.application.RecordingOrderEventPublisher;
import io.github.corobo.shop.orders.application.port.in.command.ExpireOrderCommand;
import io.github.corobo.shop.orders.domain.CancellationReason;
import io.github.corobo.shop.orders.domain.CustomerId;
import io.github.corobo.shop.orders.domain.Order;
import io.github.corobo.shop.orders.domain.OrderCancelled;
import io.github.corobo.shop.orders.domain.OrderId;
import io.github.corobo.shop.orders.domain.OrderLine;
import io.github.corobo.shop.orders.domain.OrderNotFoundException;
import io.github.corobo.shop.orders.domain.OrderStatus;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ExpireOrderServiceTest {

    private static final Instant NOW = Instant.parse("2026-11-25T10:00:00Z");
    private static final Duration WINDOW = Duration.ofMinutes(30);

    private final InMemoryOrderRepository orders = new InMemoryOrderRepository();
    private final RecordingOrderEventPublisher events = new RecordingOrderEventPublisher();
    private final ExpireOrderService service =
            new ExpireOrderService(orders, events, Clock.fixed(NOW, ZoneOffset.UTC), WINDOW);

    @Test
    void cancelsAnOrderPastItsPaymentWindow() {
        var id = placedAt(NOW.minus(WINDOW));

        service.expire(new ExpireOrderCommand(id));

        assertThat(orders.findById(id)).get().extracting(Order::status).isEqualTo(OrderStatus.CANCELLED);
        assertThat(events.published()).singleElement().isInstanceOfSatisfying(OrderCancelled.class,
                cancelled -> assertThat(cancelled.reason()).isEqualTo(CancellationReason.PAYMENT_WINDOW_EXPIRED));
    }

    @Test
    void leavesAnOrderThatNoLongerHasToExpire() {
        var recent = placedAt(NOW.minus(Duration.ofMinutes(5)));
        var cancelled = placedAt(NOW.minus(WINDOW));
        service.expire(new ExpireOrderCommand(cancelled));

        service.expire(new ExpireOrderCommand(recent));
        service.expire(new ExpireOrderCommand(cancelled));

        assertThat(orders.findById(recent)).get().extracting(Order::status).isEqualTo(OrderStatus.PENDING);
        assertThat(events.published()).hasSize(1);
    }

    @Test
    void refusesAnOrderThatDoesNotExist() {
        assertThatThrownBy(() -> service.expire(new ExpireOrderCommand(OrderId.newId())))
                .isInstanceOf(OrderNotFoundException.class);
    }

    private OrderId placedAt(Instant placedAt) {
        var order = Order.place(OrderId.newId(), new CustomerId(UUID.randomUUID()),
                List.of(new OrderLine("MUG-1", 1, 1200)), placedAt);
        order.pullEvents();
        orders.save(order);
        return order.id();
    }
}
