package io.github.corobo.shop.shipping.infrastructure.adapter.in.messaging;

/**
 * A message that is not a valid event envelope or payload. It is dead-lettered at once instead of retried.
 */
class InvalidEventException extends RuntimeException {

    InvalidEventException(String message, Throwable cause) {
        super(message, cause);
    }
}
