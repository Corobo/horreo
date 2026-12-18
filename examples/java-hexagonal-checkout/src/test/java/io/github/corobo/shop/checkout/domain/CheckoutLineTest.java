package io.github.corobo.shop.checkout.domain;

import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.util.UUID;
import org.junit.jupiter.api.Test;

class CheckoutLineTest {

    @Test
    void aLineHasAQuantityOfAtLeastOne() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new CheckoutLine(UUID.randomUUID(), 0, new Money(1200, "EUR")));
    }
}
