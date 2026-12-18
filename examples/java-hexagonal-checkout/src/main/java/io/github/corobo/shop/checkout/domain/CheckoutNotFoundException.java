package io.github.corobo.shop.checkout.domain;

/**
 * Raised when a checkout is looked up by an id that does not exist.
 */
public class CheckoutNotFoundException extends RuntimeException {

    public CheckoutNotFoundException(CheckoutId id) {
        super("Checkout " + id.value() + " does not exist");
    }
}
