package io.github.corobo.shop.orders.domain;

public record OrderLine(String sku, int quantity, long unitPriceCents) {

    public OrderLine {
        if (sku == null || sku.isBlank()) {
            throw new InvalidValueException("sku must not be blank");
        }
        if (quantity <= 0) {
            throw new InvalidValueException("quantity must be positive");
        }
        if (unitPriceCents < 0) {
            throw new InvalidValueException("unitPriceCents must not be negative");
        }
    }

    public long totalCents() {
        return quantity * unitPriceCents;
    }
}
