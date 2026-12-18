package io.github.corobo.shop.billing.usecase.boundary.in;

import io.github.corobo.shop.billing.entity.InvoiceId;

/**
 * Input of {@link PayInvoiceUseCase}.
 */
public record PayInvoiceCommand(InvoiceId invoiceId) {
}
