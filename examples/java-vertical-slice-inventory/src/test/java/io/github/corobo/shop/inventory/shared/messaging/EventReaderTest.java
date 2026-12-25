package io.github.corobo.shop.inventory.shared.messaging;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class EventReaderTest {

    private final EventReader reader = new EventReader(JsonMapper.builder().findAndAddModules().build());

    record Payload(UUID orderId) {
    }

    @Test
    void readsAnEnvelopeAndItsPayload() {
        var envelope = reader.envelope("""
                {"specversion": "1.0", "id": "1", "source": "/orders-service",
                 "type": "io.github.corobo.shop.orders.order-placed.v1", "subject": "x",
                 "time": "2026-11-25T10:00:00Z", "datacontenttype": "application/json",
                 "data": {"orderId": "7f1c0c3e-56a5-4b8e-9a3c-1b2d3e4f5a6b", "totalCents": 100}}
                """);

        assertThat(reader.payload(envelope, Payload.class).orderId()).hasToString(
                "7f1c0c3e-56a5-4b8e-9a3c-1b2d3e4f5a6b");
    }

    @Test
    void rejectsSomethingThatIsNotJson() {
        assertThatThrownBy(() -> reader.envelope("not an envelope")).isInstanceOf(InvalidEventException.class);
    }

    @Test
    void rejectsAnEnvelopeWithoutItsRequiredAttributes() {
        assertThatThrownBy(() -> reader.envelope("{\"specversion\": \"1.0\"}"))
                .isInstanceOf(InvalidEventException.class);
    }

    @Test
    void rejectsAPayloadOfTheWrongShape() {
        var envelope = reader.envelope("""
                {"specversion": "1.0", "id": "1", "source": "/orders-service", "type": "t", "subject": "x",
                 "time": "2026-11-25T10:00:00Z", "datacontenttype": "application/json",
                 "data": {"orderId": "not a uuid"}}
                """);

        assertThatThrownBy(() -> reader.payload(envelope, Payload.class)).isInstanceOf(InvalidEventException.class);
    }

    @Test
    void rejectsANullPayload() {
        var envelope = reader.envelope("""
                {"specversion": "1.0", "id": "1", "source": "/orders-service", "type": "t", "subject": "x",
                 "time": "2026-11-25T10:00:00Z", "data": null}
                """);

        assertThatThrownBy(() -> reader.payload(envelope, Payload.class)).isInstanceOf(InvalidEventException.class);
    }

    @Test
    void saysWhatItCannotReadWithoutQuotingTheEvent() {
        var envelope = reader.envelope("""
                {"specversion": "1.0", "id": "1", "source": "/orders-service", "type": "t", "subject": "x",
                 "time": "2026-11-25T10:00:00Z", "data": {"orderId": "a-secret"}}
                """);

        assertThatThrownBy(() -> reader.payload(envelope, Payload.class)).isInstanceOf(InvalidEventException.class)
                .hasNoCause().hasMessageNotContaining("a-secret").hasMessageContaining("orderId");
        assertThatThrownBy(() -> reader.envelope("a-secret")).isInstanceOf(InvalidEventException.class)
                .hasNoCause().hasMessageNotContaining("a-secret").hasMessageContaining("line 1, column 1");
    }

    @Test
    void rejectsANullBody() {
        assertThatThrownBy(() -> reader.envelope("null")).isInstanceOf(InvalidEventException.class);
    }
}
