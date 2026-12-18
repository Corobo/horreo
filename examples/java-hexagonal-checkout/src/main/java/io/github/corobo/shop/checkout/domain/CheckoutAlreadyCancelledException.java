package io.github.corobo.shop.checkout.domain;

/**
 * Raised when a checkout that was already cancelled is cancelled again.
 */
public class CheckoutAlreadyCancelledException extends RuntimeException {

    public CheckoutAlreadyCancelledException(CheckoutId id) {
        super("Checkout " + id.value() + " was already cancelled");
    }
}
