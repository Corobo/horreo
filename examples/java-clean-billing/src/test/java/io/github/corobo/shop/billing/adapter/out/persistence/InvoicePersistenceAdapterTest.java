package io.github.corobo.shop.billing.adapter.out.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.corobo.shop.billing.TestcontainersConfiguration;
import io.github.corobo.shop.billing.entity.Invoice;
import io.github.corobo.shop.billing.entity.InvoiceId;
import io.github.corobo.shop.billing.entity.InvoiceStatus;
import io.github.corobo.shop.billing.entity.Money;
import io.github.corobo.shop.billing.usecase.boundary.out.InvoiceRepository;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;

@DataJpaTest
@Import({TestcontainersConfiguration.class, InvoicePersistenceAdapter.class})
class InvoicePersistenceAdapterTest {

    @Autowired
    InvoiceRepository invoices;

    @Autowired
    TestEntityManager entityManager;

    @Test
    void storesAndRestoresAnInvoice() {
        var invoice = newInvoice();

        invoices.save(invoice);
        entityManager.flush();
        entityManager.clear();

        assertThat(invoices.findById(invoice.id())).get().usingRecursiveComparison().isEqualTo(invoice);
    }

    @Test
    void savingAgainUpdatesTheStoredInvoice() {
        var invoice = newInvoice();
        invoices.save(invoice);
        entityManager.flush();
        entityManager.clear();

        invoice.pay();
        invoices.save(invoice);
        entityManager.flush();
        entityManager.clear();

        assertThat(invoices.findById(invoice.id())).get().extracting(Invoice::status).isEqualTo(InvoiceStatus.PAID);
    }

    @Test
    void findsNothingForAnUnknownId() {
        assertThat(invoices.findById(InvoiceId.newId())).isEmpty();
    }

    private static Invoice newInvoice() {
        return Invoice.issue(InvoiceId.newId(), UUID.randomUUID(), new Money(12_50, "EUR"));
    }
}
