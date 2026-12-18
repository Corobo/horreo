package io.github.corobo.shop.billing.usecase.interactor;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.corobo.shop.billing.entity.InvoiceStatus;
import io.github.corobo.shop.billing.entity.Money;
import io.github.corobo.shop.billing.usecase.InMemoryInvoiceRepository;
import io.github.corobo.shop.billing.usecase.boundary.in.IssueInvoiceCommand;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class IssueInvoiceServiceTest {

    private final InMemoryInvoiceRepository invoices = new InMemoryInvoiceRepository();
    private final IssueInvoiceService service = new IssueInvoiceService(invoices);

    @Test
    void issuesAndStoresAnInvoice() {
        var customerId = UUID.randomUUID();
        var amount = new Money(12_50, "EUR");

        var id = service.issue(new IssueInvoiceCommand(customerId, amount));

        assertThat(invoices.findById(id)).get().satisfies(invoice -> {
            assertThat(invoice.customerId()).isEqualTo(customerId);
            assertThat(invoice.amount()).isEqualTo(amount);
            assertThat(invoice.status()).isEqualTo(InvoiceStatus.ISSUED);
        });
    }
}
