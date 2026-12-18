package io.github.corobo.shop.billing.entity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import org.junit.jupiter.api.Test;

class MoneyTest {

    @Test
    void anAmountIsAboveZero() {
        assertThatIllegalArgumentException().isThrownBy(() -> new Money(0, "EUR"));
        assertThatIllegalArgumentException().isThrownBy(() -> new Money(-1, "EUR"));
    }

    @Test
    void theSmallestAmountIsOneMinorUnit() {
        assertThat(new Money(1, "EUR").amount()).isEqualTo(1);
    }

    @Test
    void aCurrencyIsAnIsoCode() {
        assertThatIllegalArgumentException().isThrownBy(() -> new Money(100, "euro"));
        assertThatIllegalArgumentException().isThrownBy(() -> new Money(100, "eur"));
        assertThatIllegalArgumentException().isThrownBy(() -> new Money(100, null));
    }

    @Test
    void aValidAmountKeepsItsValues() {
        var money = new Money(100, "EUR");

        assertThat(money.amount()).isEqualTo(100);
        assertThat(money.currency()).isEqualTo("EUR");
    }
}
