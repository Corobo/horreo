package io.github.corobo.shop.billing.entity;

import java.util.Objects;
import java.util.UUID;

/**
 * Identity of an invoice.
 */
public record InvoiceId(UUID value) {

    public InvoiceId {
        Objects.requireNonNull(value, "value");
    }

    public static InvoiceId newId() {
        return new InvoiceId(UUID.randomUUID());
    }
}
