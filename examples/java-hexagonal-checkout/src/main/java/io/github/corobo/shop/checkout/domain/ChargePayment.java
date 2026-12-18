package io.github.corobo.shop.checkout.domain;

import java.util.UUID;

/**
 * Asks payments to charge the customer the total of a checkout.
 */
public record ChargePayment(CheckoutId checkoutId, UUID customerId, Money amount) implements FulfilmentCommand {
}
