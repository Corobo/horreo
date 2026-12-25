package io.github.corobo.shop.orders.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class OrderTest {

    private static final Instant NOW = Instant.parse("2026-11-25T10:00:00Z");

    @Test
    void totalsItsLines() {
        var order = Order.place(OrderId.newId(), UUID.randomUUID(),
                List.of(new OrderLine("MUG-1", 2, 1200), new OrderLine("PEN-1", 3, 150)), NOW);

        assertThat(order.totalCents()).isEqualTo(2850);
    }

    @Test
    void needsAtLeastOneLine() {
        assertThatExceptionOfType(InvalidValueException.class)
                .isThrownBy(() -> Order.place(OrderId.newId(), UUID.randomUUID(), List.of(), NOW));
    }

    @Test
    void hasOneLinePerSku() {
        assertThatExceptionOfType(InvalidValueException.class)
                .isThrownBy(() -> Order.place(OrderId.newId(), UUID.randomUUID(),
                        List.of(new OrderLine("MUG-1", 1, 1200), new OrderLine("MUG-1", 2, 1200)), NOW));
    }

    @Test
    void rejectsALineWithoutQuantity() {
        assertThatExceptionOfType(InvalidValueException.class).isThrownBy(() -> new OrderLine("MUG-1", 0, 1200));
    }
}
