package io.github.corobo.shop.orders.application.usecase.query;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.corobo.shop.orders.application.InMemoryOrderViews;
import io.github.corobo.shop.orders.application.port.in.query.OrderView;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class FindExpiredOrdersServiceTest {

    private static final Instant NOW = Instant.parse("2026-11-25T10:00:00Z");
    private static final Duration WINDOW = Duration.ofMinutes(30);

    private final InMemoryOrderViews views = new InMemoryOrderViews();
    private final FindExpiredOrdersService service =
            new FindExpiredOrdersService(views, Clock.fixed(NOW, ZoneOffset.UTC), WINDOW);

    @Test
    void returnsThePendingOrdersPastTheirPaymentWindowOldestFirst() {
        var expired = view("PENDING", NOW.minus(WINDOW));
        var older = view("PENDING", NOW.minus(WINDOW).minusSeconds(1));
        List.of(expired, older, view("PENDING", NOW.minus(WINDOW).plusSeconds(1)),
                view("CANCELLED", NOW.minus(WINDOW))).forEach(views::add);

        assertThat(service.find()).containsExactly(older.id(), expired.id());
    }

    private static OrderView view(String status, Instant placedAt) {
        return new OrderView(UUID.randomUUID(), UUID.randomUUID(), status, 1200, placedAt, List.of());
    }
}
