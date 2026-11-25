package io.github.corobo.shop.orders.infrastructure.adapter.out.messaging;

import io.github.corobo.shop.orders.application.port.out.OrderEventPublisher;
import io.github.corobo.shop.orders.domain.OrderCancelled;
import io.github.corobo.shop.orders.domain.OrderEvent;
import io.github.corobo.shop.orders.domain.OrderPlaced;
import io.github.corobo.shop.orders.infrastructure.adapter.messaging.Destinations;
import io.github.corobo.shop.orders.infrastructure.adapter.messaging.EventEnvelope;
import java.util.List;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/**
 * Publishes order events as versioned integration events, through the outbox in the caller's transaction.
 */
@Component
class OrderEventsOutboxAdapter implements OrderEventPublisher {

    private static final String SOURCE = "/orders-service";
    private static final String TYPE_PREFIX = "io.github.corobo.shop.orders.";

    private final Outbox outbox;
    private final JsonMapper json;

    OrderEventsOutboxAdapter(Outbox outbox, JsonMapper json) {
        this.outbox = outbox;
        this.json = json;
    }

    @Override
    public void publish(List<OrderEvent> events) {
        for (var event : events) {
            var envelope = switch (event) {
                case OrderPlaced placed -> envelope("order-placed.v1", placed, OrderPlacedV1.from(placed));
                case OrderCancelled cancelled ->
                        envelope("order-cancelled.v1", cancelled, OrderCancelledV1.from(cancelled));
            };
            outbox.append(Destinations.ORDER_EVENTS, envelope);
        }
    }

    private EventEnvelope envelope(String type, OrderEvent event, Object payload) {
        return EventEnvelope.of(SOURCE, TYPE_PREFIX + type, event.orderId().value().toString(), event.occurredAt(),
                json.valueToTree(payload));
    }
}
