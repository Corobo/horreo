package io.github.corobo.shop.billing.usecase.boundary.out;

import io.github.corobo.shop.billing.entity.Invoice;
import io.github.corobo.shop.billing.entity.InvoiceId;
import java.util.Optional;

/**
 * Stores and loads invoice aggregates.
 */
public interface InvoiceRepository {

    void save(Invoice invoice);

    Optional<Invoice> findById(InvoiceId id);
}
