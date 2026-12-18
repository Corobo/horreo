package io.github.corobo.shop.billing.usecase.interactor;

import io.github.corobo.shop.billing.entity.InvoiceNotFoundException;
import io.github.corobo.shop.billing.usecase.boundary.in.PayInvoiceCommand;
import io.github.corobo.shop.billing.usecase.boundary.in.PayInvoiceUseCase;
import io.github.corobo.shop.billing.usecase.boundary.out.InvoiceRepository;

/**
 * Pays an invoice and stores it.
 */
public class PayInvoiceService implements PayInvoiceUseCase {

    private final InvoiceRepository invoices;

    public PayInvoiceService(InvoiceRepository invoices) {
        this.invoices = invoices;
    }

    @Override
    public void pay(PayInvoiceCommand command) {
        var invoice = invoices.findById(command.invoiceId())
                .orElseThrow(() -> new InvoiceNotFoundException(command.invoiceId()));
        invoice.pay();
        invoices.save(invoice);
    }
}
