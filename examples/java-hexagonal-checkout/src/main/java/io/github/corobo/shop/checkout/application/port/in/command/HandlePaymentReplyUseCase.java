package io.github.corobo.shop.checkout.application.port.in.command;

/**
 * Moves the fulfilment of a checkout on after the payment service answered.
 */
public interface HandlePaymentReplyUseCase {

    void handle(PaymentReplyCommand command);
}
