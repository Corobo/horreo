package io.github.corobo.shop.billing.adapter.out.persistence;

import io.github.corobo.shop.billing.entity.InvoiceStatus;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;

@Entity
@Table(name = "invoice")
class InvoiceEntity {

    @Id
    private UUID id;

    private UUID customerId;

    private long amount;

    private String currency;

    @Enumerated(EnumType.STRING)
    private InvoiceStatus status;

    public InvoiceEntity() {
        // for JPA
    }

    UUID getId() {
        return id;
    }

    void setId(UUID id) {
        this.id = id;
    }

    UUID getCustomerId() {
        return customerId;
    }

    void setCustomerId(UUID customerId) {
        this.customerId = customerId;
    }

    long getAmount() {
        return amount;
    }

    void setAmount(long amount) {
        this.amount = amount;
    }

    String getCurrency() {
        return currency;
    }

    void setCurrency(String currency) {
        this.currency = currency;
    }

    InvoiceStatus getStatus() {
        return status;
    }

    void setStatus(InvoiceStatus status) {
        this.status = status;
    }
}
