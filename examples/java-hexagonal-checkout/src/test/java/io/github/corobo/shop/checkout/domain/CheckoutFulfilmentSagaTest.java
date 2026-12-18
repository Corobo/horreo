package io.github.corobo.shop.checkout.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class CheckoutFulfilmentSagaTest {

    private static final Instant NOW = Instant.parse("2026-11-26T10:00:00Z");
    private static final List<CheckoutLine> LINES = List.of(new CheckoutLine(UUID.randomUUID(), 2, new Money(1200, "EUR")));

    private final Checkout checkout = Checkout.place(CheckoutId.newId(), UUID.randomUUID(), LINES, NOW);

    @Test
    void startingAsksTheInventoryToReserveTheLines() {
        var fulfilment = CheckoutFulfilmentSaga.start(checkout, NOW);

        assertThat(fulfilment.step()).isEqualTo(FulfilmentStep.RESERVING_STOCK);
        assertThat(fulfilment.pullCommands()).containsExactly(new ReserveStock(checkout.id(), LINES));
    }

    @Test
    void reservedStockIsFollowedByChargingTheTotal() {
        var fulfilment = started();

        assertThat(fulfilment.stockReserved(NOW)).isTrue();

        assertThat(fulfilment.step()).isEqualTo(FulfilmentStep.CHARGING_PAYMENT);
        assertThat(fulfilment.pullCommands())
                .containsExactly(new ChargePayment(checkout.id(), checkout.customerId(), new Money(2400, "EUR")));
    }

    @Test
    void aChargedPaymentCompletesTheFulfilment() {
        var fulfilment = charging();

        assertThat(fulfilment.paymentCharged(NOW)).isTrue();

        assertThat(fulfilment.step()).isEqualTo(FulfilmentStep.COMPLETED);
        assertThat(fulfilment.pullCommands()).isEmpty();
    }

    @Test
    void aDeclinedPaymentReleasesTheStockAndCancels() {
        var fulfilment = charging();

        assertThat(fulfilment.paymentDeclined(NOW)).isTrue();

        assertThat(fulfilment.step()).isEqualTo(FulfilmentStep.CANCELLED);
        assertThat(fulfilment.pullCommands()).containsExactly(new ReleaseStock(checkout.id()));
    }

    @Test
    void unavailableStockCancelsWithNothingToCompensate() {
        var fulfilment = started();

        assertThat(fulfilment.stockUnavailable(NOW)).isTrue();

        assertThat(fulfilment.step()).isEqualTo(FulfilmentStep.CANCELLED);
        assertThat(fulfilment.pullCommands()).isEmpty();
    }

    @Test
    void aReplyThatDoesNotFitTheStepChangesNothing() {
        var fulfilment = charging();

        assertThat(fulfilment.stockReserved(NOW)).isFalse();
        assertThat(fulfilment.stockUnavailable(NOW)).isFalse();
        fulfilment.paymentDeclined(NOW);
        fulfilment.pullCommands();

        assertThat(fulfilment.paymentDeclined(NOW)).isFalse();
        assertThat(fulfilment.paymentCharged(NOW)).isFalse();
        assertThat(fulfilment.step()).isEqualTo(FulfilmentStep.CANCELLED);
        assertThat(fulfilment.pullCommands()).isEmpty();
    }

    private CheckoutFulfilmentSaga started() {
        var fulfilment = CheckoutFulfilmentSaga.start(checkout, NOW);
        fulfilment.pullCommands();
        return fulfilment;
    }

    private CheckoutFulfilmentSaga charging() {
        var fulfilment = started();
        fulfilment.stockReserved(NOW);
        fulfilment.pullCommands();
        return fulfilment;
    }
}
