package io.github.corobo.shop.billing.adapter.out.persistence;

import io.github.corobo.shop.billing.entity.Invoice;
import io.github.corobo.shop.billing.entity.InvoiceId;
import io.github.corobo.shop.billing.entity.Money;
import io.github.corobo.shop.billing.usecase.boundary.out.InvoiceRepository;
import java.util.Optional;
import org.springframework.stereotype.Component;

/**
 * Stores invoices in the database, mapping the aggregate to its JPA entity and back.
 */
@Component
class InvoicePersistenceAdapter implements InvoiceRepository {

    private final InvoiceJpaRepository invoices;

    InvoicePersistenceAdapter(InvoiceJpaRepository invoices) {
        this.invoices = invoices;
    }

    @Override
    public void save(Invoice invoice) {
        var entity = invoices.findById(invoice.id().value()).orElseGet(InvoiceEntity::new);
        entity.setId(invoice.id().value());
        entity.setCustomerId(invoice.customerId());
        entity.setAmount(invoice.amount().amount());
        entity.setCurrency(invoice.amount().currency());
        entity.setStatus(invoice.status());
        invoices.save(entity);
    }

    @Override
    public Optional<Invoice> findById(InvoiceId id) {
        return invoices.findById(id.value()).map(InvoicePersistenceAdapter::toDomain);
    }

    private static Invoice toDomain(InvoiceEntity entity) {
        return Invoice.restore(new InvoiceId(entity.getId()), entity.getCustomerId(),
                new Money(entity.getAmount(), entity.getCurrency()), entity.getStatus());
    }
}
