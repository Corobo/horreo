package io.github.corobo.shop.checkout.application.port.in.command;

/**
 * Moves the fulfilment of a checkout on after the inventory answered.
 */
public interface HandleStockReplyUseCase {

    void handle(StockReplyCommand command);
}
