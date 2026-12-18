package io.github.corobo.shop.checkout.infrastructure.adapter.out.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.corobo.shop.checkout.domain.CheckoutCancelled;
import io.github.corobo.shop.checkout.domain.CheckoutId;
import io.github.corobo.shop.checkout.domain.CheckoutLine;
import io.github.corobo.shop.checkout.domain.CheckoutPlaced;
import io.github.corobo.shop.checkout.domain.Money;
import io.github.corobo.shop.checkout.infrastructure.adapter.out.eventstore.StoredEvent;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Pins the stored form of each checkout event. A failure here means events already stored could no longer be read.
 */
class CheckoutEventCodecTest {

    private static final CheckoutId CHECKOUT = new CheckoutId(UUID.fromString("6b1f0a9e-4c3d-4e5f-8a7b-1c2d3e4f5a6b"));
    private static final UUID CUSTOMER = UUID.fromString("0f9e8d7c-6b5a-4c3d-9e2f-1a0b9c8d7e6f");
    private static final UUID PRODUCT = UUID.fromString("3c2b1a09-8f7e-4d6c-9b5a-4e3d2c1b0a9f");
    private static final Instant AT = Instant.parse("2026-11-26T10:00:00Z");

    private static final String PLACED_JSON = """
            {"checkoutId":{"value":"6b1f0a9e-4c3d-4e5f-8a7b-1c2d3e4f5a6b"},\
            "customerId":"0f9e8d7c-6b5a-4c3d-9e2f-1a0b9c8d7e6f",\
            "lines":[{"productId":"3c2b1a09-8f7e-4d6c-9b5a-4e3d2c1b0a9f","quantity":2,\
            "unitPrice":{"amountMinor":1200,"currency":"EUR"}}],\
            "occurredAt":"2026-11-26T10:00:00Z"}""";
    private static final String CANCELLED_JSON = """
            {"checkoutId":{"value":"6b1f0a9e-4c3d-4e5f-8a7b-1c2d3e4f5a6b"},\
            "reason":"Changed my mind","occurredAt":"2026-11-26T10:00:00Z"}""";

    @Test
    void checkoutPlacedHasAStableStoredForm() {
        var event = new CheckoutPlaced(CHECKOUT, CUSTOMER,
                List.of(new CheckoutLine(PRODUCT, 2, new Money(1200, "EUR"))), AT);

        assertThat(CheckoutEventCodec.encode(event)).isEqualTo(new StoredEvent("CheckoutPlaced", PLACED_JSON, AT));
        assertThat(CheckoutEventCodec.decode(new StoredEvent("CheckoutPlaced", PLACED_JSON, AT))).isEqualTo(event);
    }

    @Test
    void checkoutCancelledHasAStableStoredForm() {
        var event = new CheckoutCancelled(CHECKOUT, "Changed my mind", AT);

        assertThat(CheckoutEventCodec.encode(event))
                .isEqualTo(new StoredEvent("CheckoutCancelled", CANCELLED_JSON, AT));
        assertThat(CheckoutEventCodec.decode(new StoredEvent("CheckoutCancelled", CANCELLED_JSON, AT)))
                .isEqualTo(event);
    }
}
