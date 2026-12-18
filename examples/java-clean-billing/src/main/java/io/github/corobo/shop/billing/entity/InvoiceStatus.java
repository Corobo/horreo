package io.github.corobo.shop.billing.entity;

/**
 * Where an invoice is in its life: issued and waiting to be paid, or paid.
 */
public enum InvoiceStatus {
    ISSUED,
    PAID
}
