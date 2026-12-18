package io.github.corobo.shop.billing.entity;

/**
 * Raised when an invoice that was already paid is paid again.
 */
public class InvoiceAlreadyPaidException extends RuntimeException {

    public InvoiceAlreadyPaidException(InvoiceId id) {
        super("Invoice " + id.value() + " was already paid");
    }
}
