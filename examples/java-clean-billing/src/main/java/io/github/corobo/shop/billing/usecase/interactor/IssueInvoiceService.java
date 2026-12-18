package io.github.corobo.shop.billing.usecase.interactor;

import io.github.corobo.shop.billing.entity.Invoice;
import io.github.corobo.shop.billing.entity.InvoiceId;
import io.github.corobo.shop.billing.usecase.boundary.in.IssueInvoiceCommand;
import io.github.corobo.shop.billing.usecase.boundary.in.IssueInvoiceUseCase;
import io.github.corobo.shop.billing.usecase.boundary.out.InvoiceRepository;

/**
 * Issues an invoice and stores it.
 */
public class IssueInvoiceService implements IssueInvoiceUseCase {

    private final InvoiceRepository invoices;

    public IssueInvoiceService(InvoiceRepository invoices) {
        this.invoices = invoices;
    }

    @Override
    public InvoiceId issue(IssueInvoiceCommand command) {
        var invoice = Invoice.issue(InvoiceId.newId(), command.customerId(), command.amount());
        invoices.save(invoice);
        return invoice.id();
    }
}
