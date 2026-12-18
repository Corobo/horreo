package io.github.corobo.shop.billing.usecase.boundary.in;

/**
 * Pays an issued invoice.
 */
public interface PayInvoiceUseCase {

    void pay(PayInvoiceCommand command);
}
