package io.github.corobo.shop.checkout.application.port.in.command;

import io.github.corobo.shop.checkout.domain.CheckoutId;

/**
 * Input of {@link CancelCheckoutUseCase}.
 */
public record CancelCheckoutCommand(CheckoutId checkoutId, String reason) {
}
