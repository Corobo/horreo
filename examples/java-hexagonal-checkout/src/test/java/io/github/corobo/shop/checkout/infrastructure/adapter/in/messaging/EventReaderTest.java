package io.github.corobo.shop.checkout.infrastructure.adapter.in.messaging;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.corobo.shop.checkout.infrastructure.adapter.messaging.EventEnvelope;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class EventReaderTest {

    private final JsonMapper json = JsonMapper.builder().build();
    private final EventReader reader = new EventReader(json);

    @Test
    void readsAnEnvelopeAndItsPayload() {
        var checkoutId = UUID.randomUUID();
        var envelope = EventEnvelope.of("/inventory-service", "io.github.corobo.shop.inventory.stock-reserved.v1",
                UUID.randomUUID().toString(), Instant.parse("2026-11-26T10:00:00Z"),
                json.createObjectNode().put("checkoutId", checkoutId.toString()));

        var read = reader.envelope(json.writeValueAsString(envelope));

        assertThat(read).isEqualTo(envelope);
        assertThat(reader.payload(read, CheckoutReferenceV1.class)).isEqualTo(new CheckoutReferenceV1(checkoutId));
    }

    @Test
    void anUnreadableBodyIsInvalid() {
        assertThatThrownBy(() -> reader.envelope("not an envelope")).isInstanceOf(InvalidEventException.class);
    }

    @Test
    void aPayloadOfTheWrongShapeIsInvalid() {
        var envelope = EventEnvelope.of("/inventory-service", "io.github.corobo.shop.inventory.stock-reserved.v1",
                UUID.randomUUID().toString(), Instant.now(), json.createObjectNode().put("checkoutId", "not-a-uuid"));

        assertThatThrownBy(() -> reader.payload(envelope, CheckoutReferenceV1.class))
                .isInstanceOf(InvalidEventException.class);
    }

    @Test
    void rejectsANullPayload() {
        var envelope = reader.envelope("""
                {"specversion": "1.0", "id": "1", "source": "/inventory-service", "type": "t", "subject": "x",
                 "time": "2026-11-25T10:00:00Z", "data": null}
                """);

        assertThatThrownBy(() -> reader.payload(envelope, CheckoutReferenceV1.class)).isInstanceOf(InvalidEventException.class);
    }

    @Test
    void saysWhatItCannotReadWithoutQuotingTheEvent() {
        var envelope = reader.envelope("""
                {"specversion": "1.0", "id": "1", "source": "/inventory-service", "type": "t", "subject": "x",
                 "time": "2026-11-25T10:00:00Z", "data": {"checkoutId": "a-secret"}}
                """);

        assertThatThrownBy(() -> reader.payload(envelope, CheckoutReferenceV1.class)).isInstanceOf(InvalidEventException.class)
                .hasNoCause().hasMessageNotContaining("a-secret").hasMessageContaining("checkoutId");
        assertThatThrownBy(() -> reader.envelope("a-secret")).isInstanceOf(InvalidEventException.class)
                .hasNoCause().hasMessageNotContaining("a-secret").hasMessageContaining("line 1, column 1");
    }

    @Test
    void rejectsANullBody() {
        assertThatThrownBy(() -> reader.envelope("null")).isInstanceOf(InvalidEventException.class);
    }
}
