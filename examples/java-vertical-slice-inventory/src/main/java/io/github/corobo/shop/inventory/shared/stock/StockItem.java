package io.github.corobo.shop.inventory.shared.stock;

import io.github.corobo.shop.inventory.shared.validation.InvalidValueException;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Units of one SKU: what is on hand and what is already promised to orders.
 */
@Entity
@Table(name = "stock_item")
public class StockItem {

    @Id
    private String sku;

    private int onHand;

    private int reserved;

    protected StockItem() {
        // for JPA
    }

    public StockItem(String sku) {
        if (sku == null || sku.isBlank()) {
            throw new InvalidValueException("sku must not be blank");
        }
        this.sku = sku;
    }

    public void count(int unitsOnHand) {
        if (unitsOnHand < reserved) {
            throw new InvalidValueException(
                    "%s has %d units reserved; it cannot be counted as %d".formatted(sku, reserved, unitsOnHand));
        }
        this.onHand = unitsOnHand;
    }

    public boolean canReserve(int quantity) {
        return quantity > 0 && quantity <= getAvailable();
    }

    public void reserve(int quantity) {
        if (!canReserve(quantity)) {
            throw new InvalidValueException("%s has only %d units available".formatted(sku, getAvailable()));
        }
        this.reserved += quantity;
    }

    public String getSku() {
        return sku;
    }

    public int getOnHand() {
        return onHand;
    }

    public int getReserved() {
        return reserved;
    }

    public int getAvailable() {
        return onHand - reserved;
    }
}
