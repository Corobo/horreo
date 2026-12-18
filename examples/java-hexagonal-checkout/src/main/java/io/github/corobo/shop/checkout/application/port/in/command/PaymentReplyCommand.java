package io.github.corobo.shop.checkout.application.port.in.command;

import io.github.corobo.shop.checkout.domain.CheckoutId;
import java.util.Objects;

/**
 * The payment service's answer to a charge: charged or declined.
 */
public record PaymentReplyCommand(CheckoutId checkoutId, boolean charged) {

    public PaymentReplyCommand {
        Objects.requireNonNull(checkoutId, "checkoutId");
    }
}
