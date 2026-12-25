package io.github.corobo.shop.orders.application.port.in.command;

/**
 * Cancels an order whose payment window has expired.
 */
public interface ExpireOrderUseCase {

    void expire(ExpireOrderCommand command);
}
