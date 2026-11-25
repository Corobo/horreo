package io.github.corobo.shop.orders.domain;

import java.util.Objects;

/**
 * One product in an order, with the unit price agreed when the order was placed.
 */
public record OrderLine(String sku, int quantity, long unitPriceCents) {

    public OrderLine {
        Objects.requireNonNull(sku, "sku");
        if (sku.isBlank()) {
            throw new IllegalArgumentException("An order line needs a SKU");
        }
        if (quantity < 1) {
            throw new IllegalArgumentException("An order line needs a quantity of at least 1");
        }
        if (unitPriceCents < 0) {
            throw new IllegalArgumentException("A unit price cannot be negative");
        }
    }

    public long totalCents() {
        return Math.multiplyExact(unitPriceCents, quantity);
    }
}
