package io.github.corobo.shop.orders.application.port.in.command;

/**
 * Cancels every order whose payment window has expired.
 */
public interface ExpirePendingOrdersUseCase {

    void expire();
}
