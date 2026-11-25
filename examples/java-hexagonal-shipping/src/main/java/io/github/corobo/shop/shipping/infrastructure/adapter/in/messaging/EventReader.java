package io.github.corobo.shop.shipping.infrastructure.adapter.in.messaging;

import io.github.corobo.shop.shipping.infrastructure.adapter.messaging.EventEnvelope;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/**
 * Reads envelopes and payloads. Anything unreadable is an {@link InvalidEventException}.
 */
@Component
class EventReader {

    private final JsonMapper json;

    EventReader(JsonMapper json) {
        this.json = json;
    }

    EventEnvelope envelope(String body) {
        try {
            return json.readValue(body, EventEnvelope.class);
        } catch (JacksonException | NullPointerException exception) {
            throw new InvalidEventException("Not a valid event envelope", exception);
        }
    }

    <T> T payload(EventEnvelope envelope, Class<T> type) {
        try {
            return json.treeToValue(envelope.data(), type);
        } catch (JacksonException exception) {
            throw new InvalidEventException("Invalid payload for " + envelope.type(), exception);
        }
    }
}
