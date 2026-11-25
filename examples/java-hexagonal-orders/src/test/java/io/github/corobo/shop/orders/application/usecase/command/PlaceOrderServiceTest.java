package io.github.corobo.shop.orders.application.usecase.command;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.corobo.shop.orders.application.InMemoryOrderRepository;
import io.github.corobo.shop.orders.application.RecordingOrderEventPublisher;
import io.github.corobo.shop.orders.application.port.in.command.PlaceOrderCommand;
import io.github.corobo.shop.orders.domain.CustomerId;
import io.github.corobo.shop.orders.domain.OrderLine;
import io.github.corobo.shop.orders.domain.OrderPlaced;
import io.github.corobo.shop.orders.domain.OrderStatus;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class PlaceOrderServiceTest {

    private final InMemoryOrderRepository orders = new InMemoryOrderRepository();
    private final RecordingOrderEventPublisher events = new RecordingOrderEventPublisher();
    private final Clock clock = Clock.fixed(Instant.parse("2026-11-25T10:00:00Z"), ZoneOffset.UTC);
    private final PlaceOrderService service = new PlaceOrderService(orders, events, clock);

    @Test
    void storesAPendingOrder() {
        var id = service.place(new PlaceOrderCommand(new CustomerId(UUID.randomUUID()),
                List.of(new OrderLine("MUG-1", 1, 1200))));

        assertThat(orders.findById(id)).get().satisfies(order -> {
            assertThat(order.status()).isEqualTo(OrderStatus.PENDING);
            assertThat(order.placedAt()).isEqualTo(clock.instant());
        });
        assertThat(events.published()).singleElement().isInstanceOf(OrderPlaced.class);
    }
}
