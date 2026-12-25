package io.github.corobo.shop.checkout.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class CheckoutTest {

    private static final Instant NOW = Instant.parse("2026-01-10T10:00:00Z");
    private static final UUID CUSTOMER = UUID.randomUUID();
    private static final CheckoutLine MUG = new CheckoutLine(UUID.randomUUID(), 2, new Money(1200, "EUR"));

    @Test
    void aCheckoutIsPlacedNotCancelled() {
        var checkout = Checkout.place(CheckoutId.newId(), CUSTOMER, List.of(MUG), NOW);

        assertThat(checkout.cancelled()).isFalse();
        assertThat(checkout.lines()).containsExactly(MUG);
    }

    @Test
    void aCheckoutNeedsAtLeastOneLine() {
        assertThatExceptionOfType(InvalidValueException.class)
                .isThrownBy(() -> Checkout.place(CheckoutId.newId(), CUSTOMER, List.of(), NOW));
    }

    @Test
    void everyLineOfACheckoutIsPricedInTheSameCurrency() {
        var inDollars = new CheckoutLine(UUID.randomUUID(), 1, new Money(500, "USD"));

        assertThatExceptionOfType(InvalidValueException.class)
                .isThrownBy(() -> Checkout.place(CheckoutId.newId(), CUSTOMER, List.of(MUG, inDollars), NOW));
    }

    @Test
    void aCancelledCheckoutKeepsItsReason() {
        var checkout = Checkout.place(CheckoutId.newId(), CUSTOMER, List.of(MUG), NOW);

        checkout.cancel("Changed my mind", NOW);

        assertThat(checkout.cancelled()).isTrue();
        assertThat(checkout.cancellationReason()).isEqualTo("Changed my mind");
    }

    @Test
    void aCancellationNeedsAReason() {
        var checkout = Checkout.place(CheckoutId.newId(), CUSTOMER, List.of(MUG), NOW);

        assertThatExceptionOfType(InvalidValueException.class).isThrownBy(() -> checkout.cancel(" ", NOW));
    }

    @Test
    void aCancelledCheckoutCannotBeCancelledAgain() {
        var checkout = Checkout.place(CheckoutId.newId(), CUSTOMER, List.of(MUG), NOW);
        checkout.cancel("Changed my mind", NOW);

        assertThatThrownBy(() -> checkout.cancel("Again", NOW)).isInstanceOf(CheckoutAlreadyCancelledException.class);
    }

    @Test
    void placingRecordsACheckoutPlacedEvent() {
        var checkout = Checkout.place(CheckoutId.newId(), CUSTOMER, List.of(MUG), NOW);

        assertThat(checkout.pullEvents()).singleElement().isInstanceOfSatisfying(CheckoutPlaced.class, placed -> {
            assertThat(placed.checkoutId()).isEqualTo(checkout.id());
            assertThat(placed.lines()).containsExactly(MUG);
            assertThat(placed.occurredAt()).isEqualTo(NOW);
        });
        assertThat(checkout.pullEvents()).isEmpty();
    }

    @Test
    void cancellingRecordsACheckoutCancelledEvent() {
        var checkout = Checkout.place(CheckoutId.newId(), CUSTOMER, List.of(MUG), NOW);
        checkout.pullEvents();

        checkout.cancel("Changed my mind", NOW);

        assertThat(checkout.pullEvents()).singleElement().isInstanceOfSatisfying(CheckoutCancelled.class,
                cancelled -> {
                    assertThat(cancelled.reason()).isEqualTo("Changed my mind");
                    assertThat(cancelled.occurredAt()).isEqualTo(NOW);
                });
    }

    @Test
    void restoringReplaysTheHistoryWithoutRecordingEvents() {
        var id = CheckoutId.newId();
        var checkout = Checkout.restore(List.of(new CheckoutPlaced(id, CUSTOMER, List.of(MUG), NOW),
                new CheckoutCancelled(id, "Changed my mind", NOW)));

        assertThat(checkout.cancelled()).isTrue();
        assertThat(checkout.cancellationReason()).isEqualTo("Changed my mind");
        assertThat(checkout.lines()).containsExactly(MUG);
        assertThat(checkout.version()).isEqualTo(2);
        assertThat(checkout.unsavedEvents()).isEmpty();
        assertThat(checkout.pullEvents()).isEmpty();
    }

    @Test
    void aHistoryStartsWithThePlacement() {
        assertThatIllegalArgumentException().isThrownBy(() -> Checkout.restore(
                List.of(new CheckoutCancelled(CheckoutId.newId(), "Changed my mind", NOW))));
    }

    @Test
    void savingForgetsTheUnsavedEventsButNotTheOnesToPublish() {
        var checkout = Checkout.place(CheckoutId.newId(), CUSTOMER, List.of(MUG), NOW);
        checkout.cancel("Changed my mind", NOW);

        assertThat(checkout.unsavedEvents()).hasSize(2);
        checkout.markSaved();

        assertThat(checkout.version()).isEqualTo(2);
        assertThat(checkout.unsavedEvents()).isEmpty();
        assertThat(checkout.pullEvents()).hasSize(2);
    }

    @Test
    void theTotalIsTheSumOfTheLinesInTheirCurrency() {
        var tea = new CheckoutLine(UUID.randomUUID(), 3, new Money(450, "EUR"));
        var checkout = Checkout.place(CheckoutId.newId(), CUSTOMER, List.of(MUG, tea), NOW);

        assertThat(checkout.total()).isEqualTo(new Money(3750, "EUR"));
    }
}
