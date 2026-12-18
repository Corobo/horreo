package io.github.corobo.shop.checkout.infrastructure.adapter.out.persistence;

import io.github.corobo.shop.checkout.domain.CheckoutCancelled;
import io.github.corobo.shop.checkout.domain.CheckoutEvent;
import io.github.corobo.shop.checkout.domain.CheckoutPlaced;
import io.github.corobo.shop.checkout.infrastructure.adapter.out.eventstore.StoredEvent;
import tools.jackson.databind.json.JsonMapper;

/**
 * Turns checkout events into stored events and back. The type names and the JSON shape are a contract with every event
 * already stored: change them only in compatible ways, and pin them in {@code CheckoutEventCodecTest}.
 *
 * <p>It owns its JSON mapper, so that the application's Jackson settings cannot change how history is read.
 */
final class CheckoutEventCodec {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    private CheckoutEventCodec() {
    }

    static StoredEvent encode(CheckoutEvent event) {
        var type = switch (event) {
            case CheckoutPlaced placed -> "CheckoutPlaced";
            case CheckoutCancelled cancelled -> "CheckoutCancelled";
        };
        return new StoredEvent(type, JSON.writeValueAsString(event), event.occurredAt());
    }

    static CheckoutEvent decode(StoredEvent stored) {
        var type = switch (stored.type()) {
            case "CheckoutPlaced" -> CheckoutPlaced.class;
            case "CheckoutCancelled" -> CheckoutCancelled.class;
            default -> throw new IllegalStateException("Unknown checkout event type " + stored.type());
        };
        return JSON.readValue(stored.payload(), type);
    }
}
