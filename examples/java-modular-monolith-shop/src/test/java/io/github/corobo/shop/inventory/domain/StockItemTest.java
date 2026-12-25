package io.github.corobo.shop.inventory.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import org.junit.jupiter.api.Test;

class StockItemTest {

    @Test
    void reservesOnlyWhatIsAvailable() {
        var item = StockItem.empty("MUG-1");
        item.count(5);
        item.reserve(3);

        assertThat(item.available()).isEqualTo(2);
        assertThat(item.canReserve(3)).isFalse();
        assertThatIllegalArgumentException().isThrownBy(() -> item.reserve(3));
    }

    @Test
    void cannotBeCountedBelowWhatIsReserved() {
        var item = StockItem.restore("MUG-1", 5, 3);

        assertThatExceptionOfType(InvalidValueException.class).isThrownBy(() -> item.count(2));
        item.count(3);
        assertThat(item.available()).isZero();
    }

    @Test
    void cannotBeRestoredInconsistent() {
        assertThatIllegalArgumentException().isThrownBy(() -> StockItem.restore("MUG-1", 1, 2));
    }
}
