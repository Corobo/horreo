package io.github.corobo.shop.billing.entity;

/**
 * Raised when an invoice is looked up by an id that does not exist.
 */
public class InvoiceNotFoundException extends RuntimeException {

    public InvoiceNotFoundException(InvoiceId id) {
        super("Invoice " + id.value() + " does not exist");
    }
}
