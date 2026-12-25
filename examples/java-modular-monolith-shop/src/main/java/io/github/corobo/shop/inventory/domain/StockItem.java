package io.github.corobo.shop.inventory.domain;

import java.util.Objects;

/**
 * Units of one SKU: what is on hand and what is already promised to orders.
 */
public final class StockItem {

    private final String sku;
    private int onHand;
    private int reserved;

    private StockItem(String sku, int onHand, int reserved) {
        if (onHand < 0 || reserved < 0 || reserved > onHand) {
            throw new IllegalArgumentException("stock of %s is inconsistent".formatted(sku));
        }
        this.sku = Objects.requireNonNull(sku, "sku");
        this.onHand = onHand;
        this.reserved = reserved;
    }

    public static StockItem empty(String sku) {
        if (sku == null || sku.isBlank()) {
            throw new InvalidValueException("sku must not be blank");
        }
        return new StockItem(sku, 0, 0);
    }

    public static StockItem restore(String sku, int onHand, int reserved) {
        return new StockItem(sku, onHand, reserved);
    }

    public void count(int unitsOnHand) {
        if (unitsOnHand < reserved) {
            throw new InvalidValueException(
                    "%s has %d units reserved; it cannot be counted as %d".formatted(sku, reserved, unitsOnHand));
        }
        this.onHand = unitsOnHand;
    }

    public boolean canReserve(int quantity) {
        return quantity > 0 && quantity <= available();
    }

    public void reserve(int quantity) {
        if (!canReserve(quantity)) {
            throw new InvalidValueException("%s has only %d units available".formatted(sku, available()));
        }
        this.reserved += quantity;
    }

    public int available() {
        return onHand - reserved;
    }

    public String sku() {
        return sku;
    }

    public int onHand() {
        return onHand;
    }

    public int reserved() {
        return reserved;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof StockItem item && sku.equals(item.sku);
    }

    @Override
    public int hashCode() {
        return Objects.hash(sku);
    }
}
