package io.github.corobo.shop.shipping.application.usecase.projection;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.corobo.shop.shipping.application.port.in.projection.OrderCancelledFact;
import io.github.corobo.shop.shipping.application.port.in.projection.OrderPlacedFact;
import io.github.corobo.shop.shipping.application.port.out.projection.OrderSummaryChange;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class OrderSummaryProjectorTest {

    private final List<OrderSummaryChange> changes = new ArrayList<>();
    private final OrderSummaryProjector projector = new OrderSummaryProjector(changes::add);

    @Test
    void aPlacedOrderContributesItsFactsAndIsPending() {
        var placed = new OrderPlacedFact(UUID.randomUUID(), UUID.randomUUID(), 2400, Instant.now());

        projector.orderPlaced(placed);

        assertThat(changes).singleElement().isEqualTo(new OrderSummaryChange(placed.orderId(), placed.occurredAt(),
                placed.customerId(), 2400L, placed.occurredAt(), "PENDING"));
    }

    @Test
    void aCancellationContributesOnlyItsStatus() {
        var cancelled = new OrderCancelledFact(UUID.randomUUID(), Instant.now());

        projector.orderCancelled(cancelled);

        assertThat(changes).singleElement().isEqualTo(new OrderSummaryChange(cancelled.orderId(),
                cancelled.occurredAt(), null, null, null, "CANCELLED"));
    }
}
