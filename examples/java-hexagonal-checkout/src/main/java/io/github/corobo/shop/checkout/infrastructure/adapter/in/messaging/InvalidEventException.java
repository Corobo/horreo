package io.github.corobo.shop.checkout.infrastructure.adapter.in.messaging;

/**
 * A message that is not a valid event envelope or payload. It can never be processed and ends in the dead letters.
 */
public class InvalidEventException extends RuntimeException {

    InvalidEventException(String message) {
        super(message);
    }
}
