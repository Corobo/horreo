package io.github.corobo.shop.checkout.domain;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Aggregate root: a checkout a customer places with the lines to buy, all priced in one currency. A placed checkout can
 * be cancelled once, with a reason. Event sourced: its state is the result of applying its events in order, and every
 * change is recorded as a new event.
 */
public final class Checkout {

    private CheckoutId id;
    private UUID customerId;
    private List<CheckoutLine> lines;
    private String cancellationReason;
    private long version;
    private final List<CheckoutEvent> unsaved = new ArrayList<>();
    private final List<CheckoutEvent> unpublished = new ArrayList<>();

    private Checkout() {
    }

    /**
     * Places a new checkout for a customer. It has at least one line, and every line is priced in the same currency.
     * It records a {@link CheckoutPlaced} event.
     */
    public static Checkout place(CheckoutId id, UUID customerId, List<CheckoutLine> lines, Instant now) {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(customerId, "customerId");
        Objects.requireNonNull(now, "now");
        if (lines == null || lines.isEmpty()) {
            throw new IllegalArgumentException("A checkout needs at least one line");
        }
        if (lines.stream().map(line -> line.unitPrice().currency()).distinct().count() > 1) {
            throw new IllegalArgumentException("Every line of a checkout is priced in the same currency");
        }
        var checkout = new Checkout();
        checkout.record(new CheckoutPlaced(id, customerId, List.copyOf(lines), now));
        return checkout;
    }

    /**
     * Rebuilds a checkout from its stored history, oldest event first. No rule is checked again and no event is
     * recorded. Only the repository calls it.
     */
    public static Checkout restore(List<CheckoutEvent> history) {
        if (history.isEmpty() || !(history.getFirst() instanceof CheckoutPlaced)) {
            throw new IllegalArgumentException("The history of a checkout starts with CheckoutPlaced");
        }
        var checkout = new Checkout();
        history.forEach(checkout::apply);
        checkout.version = history.size();
        return checkout;
    }

    /**
     * Cancels the checkout, saying why. A checkout is cancelled only once. It records a {@link CheckoutCancelled}
     * event.
     */
    public void cancel(String reason, Instant now) {
        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException("A cancellation needs a reason");
        }
        if (cancelled()) {
            throw new CheckoutAlreadyCancelledException(id);
        }
        record(new CheckoutCancelled(id, reason, now));
    }

    /**
     * Returns the events recorded since the last call and forgets them, for publication.
     */
    public List<CheckoutEvent> pullEvents() {
        var pulled = List.copyOf(unpublished);
        unpublished.clear();
        return pulled;
    }

    /**
     * Number of events already stored: the version the store must still have when the new events are appended.
     */
    public long version() {
        return version;
    }

    /**
     * Events recorded since the checkout was loaded or last saved, oldest first. Only the repository calls it.
     */
    public List<CheckoutEvent> unsavedEvents() {
        return List.copyOf(unsaved);
    }

    /**
     * Tells the checkout that its unsaved events are stored. Only the repository calls it.
     */
    public void markSaved() {
        version += unsaved.size();
        unsaved.clear();
    }

    private void record(CheckoutEvent event) {
        apply(event);
        unsaved.add(event);
        unpublished.add(event);
    }

    private void apply(CheckoutEvent event) {
        switch (event) {
            case CheckoutPlaced placed -> {
                id = placed.checkoutId();
                customerId = placed.customerId();
                lines = List.copyOf(placed.lines());
            }
            case CheckoutCancelled cancelled -> cancellationReason = cancelled.reason();
        }
    }

    public boolean cancelled() {
        return cancellationReason != null;
    }

    /**
     * What the checkout costs: the sum of its lines, in their currency.
     */
    public Money total() {
        var amount = lines.stream()
                .mapToLong(line -> Math.multiplyExact(line.unitPrice().amountMinor(), line.quantity()))
                .reduce(0, Math::addExact);
        return new Money(amount, lines.getFirst().unitPrice().currency());
    }

    public CheckoutId id() {
        return id;
    }

    public UUID customerId() {
        return customerId;
    }

    public List<CheckoutLine> lines() {
        return lines;
    }

    /**
     * Why the checkout was cancelled, or {@code null} if it has not been.
     */
    public String cancellationReason() {
        return cancellationReason;
    }
}
