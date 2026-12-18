package io.github.corobo.shop.checkout.application.port.in.command;

import io.github.corobo.shop.checkout.domain.CheckoutId;
import java.util.Objects;

/**
 * Input of {@link StartCheckoutFulfilmentUseCase}.
 */
public record StartCheckoutFulfilmentCommand(CheckoutId checkoutId) {

    public StartCheckoutFulfilmentCommand {
        Objects.requireNonNull(checkoutId, "checkoutId");
    }
}
