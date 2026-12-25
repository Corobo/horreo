package io.github.corobo.shop.shipping.infrastructure.adapter.in.messaging;

/**
 * A message that is not a valid event envelope or payload. It can never be processed and ends in the dead letters.
 */
class InvalidEventException extends RuntimeException {

    InvalidEventException(String message) {
        super(message);
    }
}
