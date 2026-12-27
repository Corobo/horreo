package io.github.corobo.shop.shipping.infrastructure.adapter.in.messaging;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class EventReaderTest {

    private final EventReader reader = new EventReader(JsonMapper.builder().findAndAddModules().build());

    @Test
    void readsAnEnvelopeAndItsPayload() {
        var envelope = reader.envelope("""
                {"specversion": "1.0", "id": "1", "source": "/orders-service",
                 "type": "io.github.corobo.shop.orders.order-placed.v1", "subject": "x",
                 "time": "2026-11-25T10:00:00Z", "datacontenttype": "application/json",
                 "data": {"orderId": "7f1c0c3e-56a5-4b8e-9a3c-1b2d3e4f5a6b",
                          "customerId": "2c9d1f0a-8b7e-4c6d-a5f4-3e2d1c0b9a87", "totalCents": 100}}
                """);

        assertThat(reader.payload(envelope, OrderPlacedV1.class).orderId()).hasToString(
                "7f1c0c3e-56a5-4b8e-9a3c-1b2d3e4f5a6b");
    }

    @Test
    void rejectsSomethingThatIsNotJson() {
        assertThatThrownBy(() -> reader.envelope("not an envelope")).isInstanceOf(InvalidEventException.class);
    }

    @Test
    void rejectsAnEnvelopeWithoutAnId() {
        assertThatThrownBy(() -> reader.envelope("""
                {"specversion": "1.0", "source": "/orders-service", "type": "t", "subject": "x",
                 "time": "2026-11-25T10:00:00Z", "data": {}}
                """)).isInstanceOf(InvalidEventException.class);
    }

    @Test
    void rejectsANullPayload() {
        var envelope = reader.envelope("""
                {"specversion": "1.0", "id": "1", "source": "/orders-service", "type": "t", "subject": "x",
                 "time": "2026-11-25T10:00:00Z", "data": null}
                """);

        assertThatThrownBy(() -> reader.payload(envelope, OrderPlacedV1.class)).isInstanceOf(InvalidEventException.class);
    }

    @Test
    void saysWhatItCannotReadWithoutQuotingTheEvent() {
        var envelope = reader.envelope("""
                {"specversion": "1.0", "id": "1", "source": "/orders-service", "type": "t", "subject": "x",
                 "time": "2026-11-25T10:00:00Z", "data": {"orderId": "a-secret"}}
                """);

        assertThatThrownBy(() -> reader.payload(envelope, OrderPlacedV1.class)).isInstanceOf(InvalidEventException.class)
                .hasNoCause().hasMessageNotContaining("a-secret").hasMessageContaining("orderId");
        assertThatThrownBy(() -> reader.envelope("a-secret")).isInstanceOf(InvalidEventException.class)
                .hasNoCause().hasMessageNotContaining("a-secret").hasMessageContaining("line 1, column 1");
    }

    @Test
    void rejectsANullBody() {
        assertThatThrownBy(() -> reader.envelope("null")).isInstanceOf(InvalidEventException.class);
    }
}
