package io.github.corobo.shop.billing.entity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;
import org.junit.jupiter.api.Test;

class InvoiceTest {

    private static final UUID CUSTOMER = UUID.randomUUID();
    private static final Money AMOUNT = new Money(12_50, "EUR");

    @Test
    void anInvoiceIsIssuedAsIssued() {
        var invoice = Invoice.issue(InvoiceId.newId(), CUSTOMER, AMOUNT);

        assertThat(invoice.status()).isEqualTo(InvoiceStatus.ISSUED);
        assertThat(invoice.customerId()).isEqualTo(CUSTOMER);
        assertThat(invoice.amount()).isEqualTo(AMOUNT);
    }

    @Test
    void anInvoiceNeedsACustomer() {
        assertThatExceptionOfType(InvalidValueException.class)
                .isThrownBy(() -> Invoice.issue(InvoiceId.newId(), null, AMOUNT));
    }

    @Test
    void anInvoiceNeedsAnAmount() {
        assertThatExceptionOfType(InvalidValueException.class)
                .isThrownBy(() -> Invoice.issue(InvoiceId.newId(), CUSTOMER, null));
    }

    @Test
    void payingAnIssuedInvoiceMakesItPaid() {
        var invoice = Invoice.issue(InvoiceId.newId(), CUSTOMER, AMOUNT);

        invoice.pay();

        assertThat(invoice.status()).isEqualTo(InvoiceStatus.PAID);
    }

    @Test
    void aPaidInvoiceCannotBePaidAgain() {
        var invoice = Invoice.issue(InvoiceId.newId(), CUSTOMER, AMOUNT);
        invoice.pay();

        assertThatThrownBy(invoice::pay).isInstanceOf(InvoiceAlreadyPaidException.class);
        assertThat(invoice.status()).isEqualTo(InvoiceStatus.PAID);
    }
}
