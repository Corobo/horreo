package io.github.corobo.shop.orders.application.usecase.query;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.corobo.shop.orders.application.InMemoryOrderViews;
import io.github.corobo.shop.orders.application.port.in.query.OrderView;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class GetOrderServiceTest {

    @Test
    void returnsTheViewFromTheReadPort() {
        var view = new OrderView(UUID.randomUUID(), UUID.randomUUID(), "PENDING", 1200, Instant.now(), List.of());
        var views = new InMemoryOrderViews();
        views.add(view);
        var service = new GetOrderService(views);

        assertThat(service.get(view.id())).contains(view);
        assertThat(service.get(UUID.randomUUID())).isEmpty();
    }
}
