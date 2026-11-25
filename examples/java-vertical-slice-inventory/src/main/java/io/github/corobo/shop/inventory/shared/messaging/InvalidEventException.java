package io.github.corobo.shop.inventory.shared.messaging;

/**
 * A message that is not a valid event envelope or payload. It is dead-lettered at once instead of retried.
 */
public class InvalidEventException extends RuntimeException {

    public InvalidEventException(String message, Throwable cause) {
        super(message, cause);
    }
}
