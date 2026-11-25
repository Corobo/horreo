package io.github.corobo.shop.orders.application.port.in.command;

/**
 * Cancels an order at the customer's request.
 */
public interface CancelOrderUseCase {

    void cancel(CancelOrderCommand command);
}
