package io.github.corobo.shop.orders.application.usecase.command;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.corobo.shop.orders.application.InMemoryOrderRepository;
import io.github.corobo.shop.orders.application.RecordingOrderEventPublisher;
import io.github.corobo.shop.orders.domain.CancellationReason;
import io.github.corobo.shop.orders.domain.CustomerId;
import io.github.corobo.shop.orders.domain.OrderCancelled;
import io.github.corobo.shop.orders.domain.Order;
import io.github.corobo.shop.orders.domain.OrderId;
import io.github.corobo.shop.orders.domain.OrderLine;
import io.github.corobo.shop.orders.domain.OrderStatus;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ExpirePendingOrdersServiceTest {

    private static final Instant NOW = Instant.parse("2026-11-25T10:00:00Z");
    private static final Duration WINDOW = Duration.ofMinutes(30);

    private final InMemoryOrderRepository orders = new InMemoryOrderRepository();
    private final RecordingOrderEventPublisher events = new RecordingOrderEventPublisher();
    private final ExpirePendingOrdersService service =
            new ExpirePendingOrdersService(orders, events, Clock.fixed(NOW, ZoneOffset.UTC), WINDOW);

    @Test
    void cancelsOnlyOrdersPastTheirPaymentWindow() {
        var expired = placedAt(NOW.minus(WINDOW));
        var recent = placedAt(NOW.minus(Duration.ofMinutes(5)));

        service.expire();

        assertThat(orders.findById(expired.id())).get().extracting(Order::status).isEqualTo(OrderStatus.CANCELLED);
        assertThat(orders.findById(recent.id())).get().extracting(Order::status).isEqualTo(OrderStatus.PENDING);
        assertThat(events.published()).singleElement().isInstanceOfSatisfying(OrderCancelled.class,
                cancelled -> assertThat(cancelled.reason()).isEqualTo(CancellationReason.PAYMENT_WINDOW_EXPIRED));
    }

    private Order placedAt(Instant placedAt) {
        var order = Order.place(OrderId.newId(), new CustomerId(UUID.randomUUID()),
                List.of(new OrderLine("MUG-1", 1, 1200)), placedAt);
        order.pullEvents();
        orders.save(order);
        return order;
    }
}
