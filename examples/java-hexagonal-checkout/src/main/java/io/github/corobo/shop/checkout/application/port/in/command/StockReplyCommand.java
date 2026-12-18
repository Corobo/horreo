package io.github.corobo.shop.checkout.application.port.in.command;

import io.github.corobo.shop.checkout.domain.CheckoutId;
import java.util.Objects;

/**
 * The inventory's answer to a stock reservation: held or not.
 */
public record StockReplyCommand(CheckoutId checkoutId, boolean reserved) {

    public StockReplyCommand {
        Objects.requireNonNull(checkoutId, "checkoutId");
    }
}
