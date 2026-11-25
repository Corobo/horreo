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
                 "data": {"orderId": "7f1c0c3e-56a5-4b8e-9a3c-1b2d3e4f5a6b", "totalCents": 100}}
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
}
