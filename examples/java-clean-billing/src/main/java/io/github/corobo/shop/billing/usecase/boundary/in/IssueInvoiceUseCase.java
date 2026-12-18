package io.github.corobo.shop.billing.usecase.boundary.in;

import io.github.corobo.shop.billing.entity.InvoiceId;

/**
 * Issues an invoice to a customer.
 */
public interface IssueInvoiceUseCase {

    InvoiceId issue(IssueInvoiceCommand command);
}
