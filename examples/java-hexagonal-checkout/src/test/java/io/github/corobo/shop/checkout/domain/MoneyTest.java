package io.github.corobo.shop.checkout.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import org.junit.jupiter.api.Test;

class MoneyTest {

    @Test
    void anAmountIsInMinorUnitsOfACurrency() {
        var money = new Money(1999, "EUR");

        assertThat(money.amountMinor()).isEqualTo(1999);
        assertThat(money.currency()).isEqualTo("EUR");
    }

    @Test
    void anAmountIsNotNegative() {
        assertThatIllegalArgumentException().isThrownBy(() -> new Money(-1, "EUR"));
    }

    @Test
    void aCurrencyIsAnIsoCodeOfThreeUpperCaseLetters() {
        assertThatIllegalArgumentException().isThrownBy(() -> new Money(100, "eur"));
        assertThatIllegalArgumentException().isThrownBy(() -> new Money(100, "EURO"));
    }
}
