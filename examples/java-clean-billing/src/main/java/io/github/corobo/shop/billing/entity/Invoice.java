package io.github.corobo.shop.billing.entity;

import java.util.Objects;
import java.util.UUID;

/**
 * Aggregate root: an invoice that a customer owes. It is issued, and can be paid once.
 */
public final class Invoice {

    private final InvoiceId id;
    private final UUID customerId;
    private final Money amount;
    private InvoiceStatus status;

    private Invoice(InvoiceId id, UUID customerId, Money amount, InvoiceStatus status) {
        this.id = Objects.requireNonNull(id, "id");
        this.customerId = Objects.requireNonNull(customerId, "customerId");
        this.amount = Objects.requireNonNull(amount, "amount");
        this.status = Objects.requireNonNull(status, "status");
    }

    /**
     * Issues a new invoice to a customer for an amount. It starts as {@link InvoiceStatus#ISSUED}.
     */
    public static Invoice issue(InvoiceId id, UUID customerId, Money amount) {
        if (customerId == null) {
            throw new IllegalArgumentException("An invoice needs a customer");
        }
        if (amount == null) {
            throw new IllegalArgumentException("An invoice needs an amount");
        }
        return new Invoice(id, customerId, amount, InvoiceStatus.ISSUED);
    }

    /**
     * Rebuilds an invoice from stored state. No rule is checked again.
     */
    public static Invoice restore(InvoiceId id, UUID customerId, Money amount, InvoiceStatus status) {
        return new Invoice(id, customerId, amount, status);
    }

    /**
     * Pays the invoice. Only an issued invoice can be paid.
     */
    public void pay() {
        if (status == InvoiceStatus.PAID) {
            throw new InvoiceAlreadyPaidException(id);
        }
        status = InvoiceStatus.PAID;
    }

    public InvoiceId id() {
        return id;
    }

    public UUID customerId() {
        return customerId;
    }

    public Money amount() {
        return amount;
    }

    public InvoiceStatus status() {
        return status;
    }
}
