package io.github.corobo.shop.inventory.shared.stock;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import io.github.corobo.shop.inventory.shared.validation.InvalidValueException;
import org.junit.jupiter.api.Test;

class StockItemTest {

    @Test
    void reservesOnlyWhatIsAvailable() {
        var item = new StockItem("MUG-1");
        item.count(5);
        item.reserve(3);

        assertThat(item.getAvailable()).isEqualTo(2);
        assertThat(item.canReserve(3)).isFalse();
        assertThatExceptionOfType(InvalidValueException.class).isThrownBy(() -> item.reserve(3));
    }

    @Test
    void cannotBeCountedBelowWhatIsReserved() {
        var item = new StockItem("MUG-1");
        item.count(5);
        item.reserve(3);

        assertThatExceptionOfType(InvalidValueException.class).isThrownBy(() -> item.count(2));
        item.count(3);
        assertThat(item.getAvailable()).isZero();
    }

    @Test
    void needsASku() {
        assertThatExceptionOfType(InvalidValueException.class).isThrownBy(() -> new StockItem(" "));
    }
}
