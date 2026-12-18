package io.github.corobo.shop.checkout.domain;

/**
 * Compensation of {@link ReserveStock}: asks the inventory to give back what it holds for a checkout.
 */
public record ReleaseStock(CheckoutId checkoutId) implements FulfilmentCommand {
}
