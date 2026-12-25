package io.github.corobo.shop.billing.entity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import org.junit.jupiter.api.Test;

class MoneyTest {

    @Test
    void anAmountIsAboveZero() {
        assertThatExceptionOfType(InvalidValueException.class).isThrownBy(() -> new Money(0, "EUR"));
        assertThatExceptionOfType(InvalidValueException.class).isThrownBy(() -> new Money(-1, "EUR"));
    }

    @Test
    void theSmallestAmountIsOneMinorUnit() {
        assertThat(new Money(1, "EUR").amount()).isEqualTo(1);
    }

    @Test
    void aCurrencyIsAnIsoCode() {
        assertThatExceptionOfType(InvalidValueException.class).isThrownBy(() -> new Money(100, "euro"));
        assertThatExceptionOfType(InvalidValueException.class).isThrownBy(() -> new Money(100, "eur"));
        assertThatExceptionOfType(InvalidValueException.class).isThrownBy(() -> new Money(100, null));
    }

    @Test
    void aValidAmountKeepsItsValues() {
        var money = new Money(100, "EUR");

        assertThat(money.amount()).isEqualTo(100);
        assertThat(money.currency()).isEqualTo("EUR");
    }
}
