package io.github.corobo.shop.billing.usecase;

import io.github.corobo.shop.billing.entity.Invoice;
import io.github.corobo.shop.billing.entity.InvoiceId;
import io.github.corobo.shop.billing.usecase.boundary.out.InvoiceRepository;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Fake of {@link InvoiceRepository} for use case tests.
 */
public class InMemoryInvoiceRepository implements InvoiceRepository {

    private final Map<InvoiceId, Invoice> invoices = new LinkedHashMap<>();

    @Override
    public void save(Invoice invoice) {
        invoices.put(invoice.id(), invoice);
    }

    @Override
    public Optional<Invoice> findById(InvoiceId id) {
        return Optional.ofNullable(invoices.get(id));
    }
}
