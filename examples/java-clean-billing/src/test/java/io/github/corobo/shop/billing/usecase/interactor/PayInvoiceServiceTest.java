package io.github.corobo.shop.billing.usecase.interactor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.corobo.shop.billing.entity.Invoice;
import io.github.corobo.shop.billing.entity.InvoiceId;
import io.github.corobo.shop.billing.entity.InvoiceNotFoundException;
import io.github.corobo.shop.billing.entity.InvoiceStatus;
import io.github.corobo.shop.billing.entity.Money;
import io.github.corobo.shop.billing.usecase.InMemoryInvoiceRepository;
import io.github.corobo.shop.billing.usecase.boundary.in.PayInvoiceCommand;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class PayInvoiceServiceTest {

    private final InMemoryInvoiceRepository invoices = new InMemoryInvoiceRepository();
    private final PayInvoiceService service = new PayInvoiceService(invoices);

    @Test
    void paysAnExistingInvoice() {
        var invoice = Invoice.issue(InvoiceId.newId(), UUID.randomUUID(), new Money(12_50, "EUR"));
        invoices.save(invoice);

        service.pay(new PayInvoiceCommand(invoice.id()));

        assertThat(invoices.findById(invoice.id())).get().extracting(Invoice::status).isEqualTo(InvoiceStatus.PAID);
    }

    @Test
    void failsForAnUnknownInvoice() {
        assertThatThrownBy(() -> service.pay(new PayInvoiceCommand(InvoiceId.newId())))
                .isInstanceOf(InvoiceNotFoundException.class);
    }
}
