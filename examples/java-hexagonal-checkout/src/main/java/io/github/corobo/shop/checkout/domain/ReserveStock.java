package io.github.corobo.shop.checkout.domain;

import java.util.List;

/**
 * Asks the inventory to hold the products of a checkout. The reservation is known by the checkout id.
 */
public record ReserveStock(CheckoutId checkoutId, List<CheckoutLine> lines) implements FulfilmentCommand {

    public ReserveStock {
        lines = List.copyOf(lines);
    }
}
