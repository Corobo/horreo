package io.github.corobo.shop.orders.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class OrderTest {

    private static final Instant NOW = Instant.parse("2026-11-25T10:00:00Z");
    private static final CustomerId CUSTOMER = new CustomerId(UUID.randomUUID());
    private static final List<OrderLine> LINES = List.of(new OrderLine("MUG-1", 2, 1200), new OrderLine("TEA-7", 1, 450));

    @Test
    void placingAnOrderRecordsAnOrderPlacedEventWithTheTotal() {
        var order = Order.place(OrderId.newId(), CUSTOMER, LINES, NOW);

        assertThat(order.status()).isEqualTo(OrderStatus.PENDING);
        assertThat(order.totalCents()).isEqualTo(2850);
        assertThat(order.pullEvents()).singleElement().isInstanceOfSatisfying(OrderPlaced.class,
                placed -> assertThat(placed.totalCents()).isEqualTo(2850));
        assertThat(order.pullEvents()).isEmpty();
    }

    @Test
    void anOrderNeedsAtLeastOneLine() {
        assertThatExceptionOfType(InvalidValueException.class)
                .isThrownBy(() -> Order.place(OrderId.newId(), CUSTOMER, List.of(), NOW));
    }

    @Test
    void cancellingRecordsTheReason() {
        var order = Order.place(OrderId.newId(), CUSTOMER, LINES, NOW);
        order.pullEvents();

        order.cancel(CancellationReason.CUSTOMER_REQUEST, NOW);

        assertThat(order.status()).isEqualTo(OrderStatus.CANCELLED);
        assertThat(order.pullEvents()).singleElement().isInstanceOfSatisfying(OrderCancelled.class,
                cancelled -> assertThat(cancelled.reason()).isEqualTo(CancellationReason.CUSTOMER_REQUEST));
    }

    @Test
    void aCancelledOrderCannotBeCancelledAgain() {
        var order = Order.place(OrderId.newId(), CUSTOMER, LINES, NOW);
        order.cancel(CancellationReason.CUSTOMER_REQUEST, NOW);

        assertThatThrownBy(() -> order.cancel(CancellationReason.CUSTOMER_REQUEST, NOW))
                .isInstanceOf(OrderAlreadyCancelledException.class);
    }

    @Test
    void thePaymentWindowExpiresOnlyForPendingOrders() {
        var window = Duration.ofMinutes(30);
        var order = Order.place(OrderId.newId(), CUSTOMER, LINES, NOW);

        assertThat(order.paymentWindowExpired(window, NOW.plus(Duration.ofMinutes(29)))).isFalse();
        assertThat(order.paymentWindowExpired(window, NOW.plus(window))).isTrue();

        order.cancel(CancellationReason.CUSTOMER_REQUEST, NOW);
        assertThat(order.paymentWindowExpired(window, NOW.plus(window))).isFalse();
    }

    @Test
    void restoringDoesNotRecordEvents() {
        var order = Order.restore(OrderId.newId(), CUSTOMER, LINES, NOW, OrderStatus.PENDING);

        assertThat(order.pullEvents()).isEmpty();
    }
}
