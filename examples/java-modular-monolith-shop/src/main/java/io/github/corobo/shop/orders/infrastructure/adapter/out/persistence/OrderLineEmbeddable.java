package io.github.corobo.shop.orders.infrastructure.adapter.out.persistence;

import jakarta.persistence.Embeddable;

@Embeddable
public record OrderLineEmbeddable(String sku, int quantity, long unitPriceCents) {
}
