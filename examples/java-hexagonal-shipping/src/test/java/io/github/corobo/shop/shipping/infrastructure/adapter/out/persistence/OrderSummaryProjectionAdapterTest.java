package io.github.corobo.shop.shipping.infrastructure.adapter.out.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.corobo.shop.shipping.TestcontainersConfiguration;
import io.github.corobo.shop.shipping.application.port.in.query.OrderSummaryView;
import io.github.corobo.shop.shipping.application.port.out.projection.OrderSummaryChange;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;

@DataJpaTest
@Import({TestcontainersConfiguration.class, OrderSummaryProjectionAdapter.class})
class OrderSummaryProjectionAdapterTest {

    private static final Instant PLACED_AT = Instant.now().truncatedTo(ChronoUnit.MICROS);
    private static final Instant CANCELLED_AT = PLACED_AT.plus(Duration.ofMinutes(5));

    @Autowired
    OrderSummaryProjectionAdapter adapter;

    @Test
    void appliesEventsInOrder() {
        var orderId = UUID.randomUUID();
        var customerId = UUID.randomUUID();

        adapter.apply(placed(orderId, customerId));
        adapter.apply(cancelled(orderId));

        assertThat(adapter.findById(orderId))
                .contains(new OrderSummaryView(orderId, customerId, 2400L, PLACED_AT, "CANCELLED"));
    }

    @Test
    void anOlderEventArrivingLateFillsInFactsButDoesNotMoveTheStatusBack() {
        var orderId = UUID.randomUUID();
        var customerId = UUID.randomUUID();

        adapter.apply(cancelled(orderId));
        assertThat(adapter.findById(orderId))
                .contains(new OrderSummaryView(orderId, null, null, null, "CANCELLED"));

        adapter.apply(placed(orderId, customerId));
        adapter.apply(placed(orderId, customerId));

        assertThat(adapter.findById(orderId))
                .contains(new OrderSummaryView(orderId, customerId, 2400L, PLACED_AT, "CANCELLED"));
    }

    @Test
    void findsNothingForAnUnknownOrder() {
        assertThat(adapter.findById(UUID.randomUUID())).isEmpty();
    }

    private static OrderSummaryChange placed(UUID orderId, UUID customerId) {
        return new OrderSummaryChange(orderId, PLACED_AT, customerId, 2400L, PLACED_AT, "PENDING");
    }

    private static OrderSummaryChange cancelled(UUID orderId) {
        return new OrderSummaryChange(orderId, CANCELLED_AT, null, null, null, "CANCELLED");
    }
}
