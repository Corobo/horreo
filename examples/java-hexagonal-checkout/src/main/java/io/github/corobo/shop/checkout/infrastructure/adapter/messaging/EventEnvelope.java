package io.github.corobo.shop.checkout.infrastructure.adapter.messaging;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import tools.jackson.databind.JsonNode;

/**
 * Envelope of every integration event, with the attributes of CloudEvents 1.0. It is the whole message body
 * (structured mode) on every broker.
 *
 * @param specversion CloudEvents version, always {@value #SPEC_VERSION}
 * @param id unique id of the event; consumers use it to detect duplicates
 * @param source the producing service, as {@code /<service name>}
 * @param type the event type, as the publisher's contract names it
 * @param subject id of the aggregate the event is about
 * @param time when the change happened
 * @param datacontenttype media type of {@code data}, always {@code application/json}
 * @param data the versioned payload
 */
public record EventEnvelope(String specversion, String id, String source, String type, String subject, Instant time,
        String datacontenttype, JsonNode data) {

    public static final String SPEC_VERSION = "1.0";
    public static final String MEDIA_TYPE = "application/cloudevents+json";

    public EventEnvelope {
        Objects.requireNonNull(specversion, "specversion");
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(source, "source");
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(subject, "subject");
        Objects.requireNonNull(time, "time");
        Objects.requireNonNull(data, "data");
    }

    public static EventEnvelope of(String source, String type, String subject, Instant time, JsonNode data) {
        return new EventEnvelope(SPEC_VERSION, UUID.randomUUID().toString(), source, type, subject, time,
                "application/json", data);
    }
}
