package io.github.corobo.shop.inventory.domain;

/**
 * A value the model refuses. The message states the rule and is safe to show to whoever sent the value.
 */
public class InvalidValueException extends IllegalArgumentException {

    public InvalidValueException(String message) {
        super(message);
    }
}
