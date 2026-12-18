package io.github.corobo.shop.checkout.application.port.in.command;

/**
 * Starts fulfilling a placed checkout. Starting it again does nothing.
 */
public interface StartCheckoutFulfilmentUseCase {

    void start(StartCheckoutFulfilmentCommand command);
}
