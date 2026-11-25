package io.github.corobo.shop.orders.application.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.corobo.shop.orders.application.InMemoryOrderRepository;
import io.github.corobo.shop.orders.application.port.in.PlaceOrderCommand;
import io.github.corobo.shop.orders.domain.Order;
import io.github.corobo.shop.orders.domain.OrderLine;
import io.github.corobo.shop.orders.domain.OutOfStockException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class PlaceOrderServiceTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-11-25T10:00:00Z"), ZoneOffset.UTC);
    private static final PlaceOrderCommand COMMAND =
            new PlaceOrderCommand(UUID.randomUUID(), List.of(new OrderLine("MUG-1", 2, 1200)));

    private final InMemoryOrderRepository orders = new InMemoryOrderRepository();
    private final List<Order> placed = new ArrayList<>();

    @Test
    void storesTheOrderAndAnnouncesItWhenItsStockIsReserved() {
        var service = new PlaceOrderService(orders, order -> true, placed::add, CLOCK);

        var id = service.place(COMMAND);

        assertThat(orders.findById(id)).get().satisfies(order -> {
            assertThat(order.totalCents()).isEqualTo(2400);
            assertThat(order.placedAt()).isEqualTo(CLOCK.instant());
        });
        assertThat(placed).extracting(Order::id).containsExactly(id);
    }

    @Test
    void rejectsTheOrderWhenItsStockCannotBeReserved() {
        var service = new PlaceOrderService(orders, order -> false, placed::add, CLOCK);

        assertThatThrownBy(() -> service.place(COMMAND)).isInstanceOf(OutOfStockException.class);
        assertThat(placed).isEmpty();
    }
}
