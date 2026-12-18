package io.github.corobo.shop.checkout.domain;

/**
 * A request the fulfilment of a checkout sends to another service.
 */
public sealed interface FulfilmentCommand permits ReserveStock, ChargePayment, ReleaseStock {

    CheckoutId checkoutId();
}
