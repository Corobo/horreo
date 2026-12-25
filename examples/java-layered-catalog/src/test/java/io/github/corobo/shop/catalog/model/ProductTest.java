package io.github.corobo.shop.catalog.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import java.util.UUID;
import org.junit.jupiter.api.Test;

class ProductTest {

    @Test
    void stripsTheName() {
        var product = new Product(UUID.randomUUID(), "  Mug ", 1200);

        assertThat(product.getName()).isEqualTo("Mug");
    }

    @Test
    void rejectsABlankName() {
        assertThatExceptionOfType(InvalidValueException.class)
                .isThrownBy(() -> new Product(UUID.randomUUID(), " ", 1200));
    }

    @Test
    void rejectsANegativePrice() {
        assertThatExceptionOfType(InvalidValueException.class)
                .isThrownBy(() -> new Product(UUID.randomUUID(), "Mug", -1));
    }
}
