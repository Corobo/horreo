package io.github.corobo.shop.checkout.domain;

import static org.assertj.core.api.Assertions.assertThatExceptionOfType;


import java.util.UUID;
import org.junit.jupiter.api.Test;

class CheckoutLineTest {

    @Test
    void aLineHasAQuantityOfAtLeastOne() {
        assertThatExceptionOfType(InvalidValueException.class)
                .isThrownBy(() -> new CheckoutLine(UUID.randomUUID(), 0, new Money(1200, "EUR")));
    }
}
