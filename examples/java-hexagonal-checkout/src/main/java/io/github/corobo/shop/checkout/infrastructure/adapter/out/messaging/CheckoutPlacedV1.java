package io.github.corobo.shop.checkout.infrastructure.adapter.out.messaging;

import io.github.corobo.shop.checkout.domain.CheckoutPlaced;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Payload of {@code checkout-placed.v1}: a customer placed a checkout.
 */
record CheckoutPlacedV1(UUID checkoutId, UUID customerId, List<Line> lines, Instant placedAt) {

    /**
     * One line of the checkout: a quantity of a product at a unit price in the minor units of its currency.
     */
    record Line(UUID productId, int quantity, long unitPriceMinor, String currency) {
    }

    static CheckoutPlacedV1 from(CheckoutPlaced event) {
        return new CheckoutPlacedV1(event.checkoutId().value(), event.customerId(),
                event.lines().stream()
                        .map(line -> new Line(line.productId(), line.quantity(), line.unitPrice().amountMinor(),
                                line.unitPrice().currency()))
                        .toList(),
                event.occurredAt());
    }
}
