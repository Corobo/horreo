package io.github.corobo.shop.checkout.infrastructure.adapter.out.persistence;

import io.github.corobo.shop.checkout.domain.CheckoutCancelled;
import io.github.corobo.shop.checkout.domain.CheckoutEvent;
import io.github.corobo.shop.checkout.domain.CheckoutPlaced;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * Keeps the current state of each checkout in its table, from the events just appended and in the same transaction.
 * The table serves the queries and the finders; the event store stays the source of truth.
 */
@Component
class CheckoutProjector {

    private final CheckoutJpaRepository checkouts;

    CheckoutProjector(CheckoutJpaRepository checkouts) {
        this.checkouts = checkouts;
    }

    void project(List<CheckoutEvent> events) {
        for (var event : events) {
            switch (event) {
                case CheckoutPlaced placed -> {
                    var entity = new CheckoutEntity();
                    entity.setId(placed.checkoutId().value());
                    entity.setCustomerId(placed.customerId());
                    entity.replaceLines(placed.lines().stream()
                            .map(line -> new CheckoutLineEmbeddable(line.productId(), line.quantity(),
                                    line.unitPrice().amountMinor(), line.unitPrice().currency()))
                            .toList());
                    checkouts.save(entity);
                }
                case CheckoutCancelled cancelled -> checkouts.findById(cancelled.checkoutId().value())
                        .orElseThrow(() -> new IllegalStateException("No view for checkout " + cancelled.checkoutId()))
                        .setCancellationReason(cancelled.reason());
            }
        }
    }
}
