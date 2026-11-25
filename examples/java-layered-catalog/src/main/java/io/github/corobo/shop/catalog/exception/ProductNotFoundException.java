package io.github.corobo.shop.catalog.exception;

import java.util.UUID;

/**
 * Raised when a product is looked up by an id that does not exist.
 */
public class ProductNotFoundException extends RuntimeException {

    public ProductNotFoundException(UUID id) {
        super("Product " + id + " does not exist");
    }
}
