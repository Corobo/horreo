package io.github.corobo.shop.checkout.domain;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Saga that takes a placed checkout through the services that fulfil it: reserve the stock, then charge the payment.
 * If a step fails, the steps already done are compensated and the checkout is cancelled.
 *
 * <p>It decides what to ask next from each reply and records those requests as commands. A reply that does not fit
 * the current step (a duplicate, or one arriving after the saga ended) changes nothing.
 */
public final class CheckoutFulfilmentSaga {

    private final CheckoutId checkoutId;
    private final UUID customerId;
    private final Money amount;
    private final Instant startedAt;
    private FulfilmentStep step;
    private Instant updatedAt;
    private final long version;
    private final List<FulfilmentCommand> commands = new ArrayList<>();

    private CheckoutFulfilmentSaga(CheckoutId checkoutId, UUID customerId, Money amount, Instant startedAt,
            FulfilmentStep step, Instant updatedAt, long version) {
        this.checkoutId = Objects.requireNonNull(checkoutId, "checkoutId");
        this.customerId = Objects.requireNonNull(customerId, "customerId");
        this.amount = Objects.requireNonNull(amount, "amount");
        this.startedAt = Objects.requireNonNull(startedAt, "startedAt");
        this.step = Objects.requireNonNull(step, "step");
        this.updatedAt = Objects.requireNonNull(updatedAt, "updatedAt");
        this.version = version;
    }

    /**
     * Starts fulfilling a placed checkout: asks the inventory to reserve its lines.
     */
    public static CheckoutFulfilmentSaga start(Checkout checkout, Instant now) {
        var fulfilment = new CheckoutFulfilmentSaga(checkout.id(), checkout.customerId(), checkout.total(), now,
                FulfilmentStep.RESERVING_STOCK, now, 0);
        fulfilment.commands.add(new ReserveStock(checkout.id(), checkout.lines()));
        return fulfilment;
    }

    /**
     * Rebuilds a fulfilment from stored state. No rule is checked again and no command is recorded.
     */
    public static CheckoutFulfilmentSaga restore(CheckoutId checkoutId, UUID customerId, Money amount,
            Instant startedAt, FulfilmentStep step, Instant updatedAt, long version) {
        return new CheckoutFulfilmentSaga(checkoutId, customerId, amount, startedAt, step, updatedAt, version);
    }

    /**
     * The stock is held: charge the customer. Returns whether the reply was applied.
     */
    public boolean stockReserved(Instant now) {
        if (step != FulfilmentStep.RESERVING_STOCK) {
            return false;
        }
        moveTo(FulfilmentStep.CHARGING_PAYMENT, now);
        commands.add(new ChargePayment(checkoutId, customerId, amount));
        return true;
    }

    /**
     * The stock could not be held: nothing to compensate, the checkout is cancelled. Returns whether the reply was
     * applied.
     */
    public boolean stockUnavailable(Instant now) {
        if (step != FulfilmentStep.RESERVING_STOCK) {
            return false;
        }
        moveTo(FulfilmentStep.CANCELLED, now);
        return true;
    }

    /**
     * The customer was charged: the checkout is fulfilled. Returns whether the reply was applied.
     */
    public boolean paymentCharged(Instant now) {
        if (step != FulfilmentStep.CHARGING_PAYMENT) {
            return false;
        }
        moveTo(FulfilmentStep.COMPLETED, now);
        return true;
    }

    /**
     * The payment was declined: release the reserved stock, and the checkout is cancelled. Returns whether the reply
     * was applied.
     */
    public boolean paymentDeclined(Instant now) {
        if (step != FulfilmentStep.CHARGING_PAYMENT) {
            return false;
        }
        moveTo(FulfilmentStep.CANCELLED, now);
        commands.add(new ReleaseStock(checkoutId));
        return true;
    }

    /**
     * Returns the commands recorded since the last call and forgets them.
     */
    public List<FulfilmentCommand> pullCommands() {
        var pulled = List.copyOf(commands);
        commands.clear();
        return pulled;
    }

    private void moveTo(FulfilmentStep next, Instant now) {
        step = next;
        updatedAt = now;
    }

    public CheckoutId checkoutId() {
        return checkoutId;
    }

    public UUID customerId() {
        return customerId;
    }

    public Money amount() {
        return amount;
    }

    public Instant startedAt() {
        return startedAt;
    }

    public FulfilmentStep step() {
        return step;
    }

    public Instant updatedAt() {
        return updatedAt;
    }

    /**
     * Version of the stored state this fulfilment was loaded from, 0 if it is new. Saving fails if it changed.
     */
    public long version() {
        return version;
    }
}
