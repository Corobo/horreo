package io.github.corobo.shop.orders.infrastructure.adapter.out.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

@Embeddable
class OrderLineEmbeddable {

    private String sku;

    private int quantity;

    @Column(name = "unit_price_cents")
    private long unitPriceCents;

    protected OrderLineEmbeddable() {
        // for JPA
    }

    OrderLineEmbeddable(String sku, int quantity, long unitPriceCents) {
        this.sku = sku;
        this.quantity = quantity;
        this.unitPriceCents = unitPriceCents;
    }

    String getSku() {
        return sku;
    }

    int getQuantity() {
        return quantity;
    }

    long getUnitPriceCents() {
        return unitPriceCents;
    }
}
