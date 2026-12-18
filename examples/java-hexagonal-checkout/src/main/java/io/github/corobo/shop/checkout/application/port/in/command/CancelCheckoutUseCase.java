package io.github.corobo.shop.checkout.application.port.in.command;

/**
 * Cancels a placed checkout, with a reason.
 */
public interface CancelCheckoutUseCase {

    void cancel(CancelCheckoutCommand command);
}
