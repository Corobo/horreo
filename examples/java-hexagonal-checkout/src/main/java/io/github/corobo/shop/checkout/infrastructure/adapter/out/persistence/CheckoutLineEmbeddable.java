package io.github.corobo.shop.checkout.infrastructure.adapter.out.persistence;

import jakarta.persistence.Embeddable;
import java.util.UUID;

@Embeddable
class CheckoutLineEmbeddable {

    private UUID productId;

    private int quantity;

    private long unitPriceMinor;

    private String currency;

    protected CheckoutLineEmbeddable() {
        // for JPA
    }

    CheckoutLineEmbeddable(UUID productId, int quantity, long unitPriceMinor, String currency) {
        this.productId = productId;
        this.quantity = quantity;
        this.unitPriceMinor = unitPriceMinor;
        this.currency = currency;
    }

    UUID getProductId() {
        return productId;
    }

    int getQuantity() {
        return quantity;
    }

    long getUnitPriceMinor() {
        return unitPriceMinor;
    }

    String getCurrency() {
        return currency;
    }
}
