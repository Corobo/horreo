package io.github.corobo.shop.checkout.infrastructure.adapter.out.messaging;

import io.github.corobo.shop.checkout.application.port.out.CheckoutEventPublisher;
import io.github.corobo.shop.checkout.domain.CheckoutCancelled;
import io.github.corobo.shop.checkout.domain.CheckoutEvent;
import io.github.corobo.shop.checkout.domain.CheckoutPlaced;
import io.github.corobo.shop.checkout.infrastructure.adapter.messaging.Destinations;
import io.github.corobo.shop.checkout.infrastructure.adapter.messaging.EventEnvelope;
import java.util.List;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/**
 * Maps the domain events of a checkout to their published contracts and appends them to the outbox.
 */
@Component
class CheckoutEventsOutboxAdapter implements CheckoutEventPublisher {

    private static final String SOURCE = "/checkout-service";
    private static final String TYPE_PREFIX = "io.github.corobo.shop.checkout.";

    private final Outbox outbox;
    private final JsonMapper json;

    CheckoutEventsOutboxAdapter(Outbox outbox, JsonMapper json) {
        this.outbox = outbox;
        this.json = json;
    }

    @Override
    public void publish(List<CheckoutEvent> events) {
        for (var event : events) {
            var envelope = switch (event) {
                case CheckoutPlaced placed -> envelope("checkout-placed.v1", placed, CheckoutPlacedV1.from(placed));
                case CheckoutCancelled cancelled ->
                        envelope("checkout-cancelled.v1", cancelled, CheckoutCancelledV1.from(cancelled));
            };
            outbox.append(Destinations.CHECKOUT_EVENTS, envelope);
        }
    }

    private EventEnvelope envelope(String type, CheckoutEvent event, Object payload) {
        return EventEnvelope.of(SOURCE, TYPE_PREFIX + type, event.checkoutId().value().toString(), event.occurredAt(),
                json.valueToTree(payload));
    }
}
