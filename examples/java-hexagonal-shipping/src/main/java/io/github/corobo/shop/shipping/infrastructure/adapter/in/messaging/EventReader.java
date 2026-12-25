package io.github.corobo.shop.shipping.infrastructure.adapter.in.messaging;

import io.github.corobo.shop.shipping.infrastructure.adapter.messaging.EventEnvelope;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/**
 * Reads envelopes and payloads. Anything unreadable is an {@link InvalidEventException}, which says what failed and
 * where, and never quotes the event.
 */
@Component
class EventReader {

    private final JsonMapper json;

    EventReader(JsonMapper json) {
        this.json = json;
    }

    EventEnvelope envelope(String body) {
        EventEnvelope envelope;
        try {
            envelope = json.readValue(body, EventEnvelope.class);
        } catch (JacksonException exception) {
            throw new InvalidEventException("Not a valid event envelope: " + describe(exception));
        }
        if (envelope == null) {
            throw new InvalidEventException("Not a valid event envelope: null");
        }
        return envelope;
    }

    <T> T payload(EventEnvelope envelope, Class<T> type) {
        if (envelope.data().isNull()) {
            throw new InvalidEventException("No payload for " + envelope.type());
        }
        try {
            return json.treeToValue(envelope.data(), type);
        } catch (JacksonException exception) {
            throw new InvalidEventException("Invalid payload for " + envelope.type() + ": " + describe(exception));
        }
    }

    /** The exception, the field and the position; its message and the keys of a map are contents of the event. */
    private static String describe(JacksonException exception) {
        var description = new StringBuilder(exception.getClass().getSimpleName());
        if (!exception.getPath().isEmpty()) {
            description.append(" at ").append(exception.getPath().stream()
                    .map(step -> step.getPropertyName() == null ? "[" + step.getIndex() + "]"
                            : step.from() instanceof Map ? "[key]" : step.getPropertyName())
                    .collect(Collectors.joining(".")));
        }
        var location = exception.getLocation();
        if (location != null && location.getLineNr() > 0) {
            description.append(", line ").append(location.getLineNr()).append(", column ").append(location.getColumnNr());
        }
        return description.toString();
    }
}
