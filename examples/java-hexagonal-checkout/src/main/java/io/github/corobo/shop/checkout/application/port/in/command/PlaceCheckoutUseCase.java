package io.github.corobo.shop.checkout.application.port.in.command;

import io.github.corobo.shop.checkout.domain.CheckoutId;

/**
 * Places a checkout for a customer.
 */
public interface PlaceCheckoutUseCase {

    CheckoutId place(PlaceCheckoutCommand command);
}
