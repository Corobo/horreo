package io.github.corobo.shop.checkout.application.usecase.command;

import io.github.corobo.shop.checkout.application.port.in.command.CancelCheckoutCommand;
import io.github.corobo.shop.checkout.application.port.in.command.CancelCheckoutUseCase;
import io.github.corobo.shop.checkout.application.port.out.CheckoutEventPublisher;
import io.github.corobo.shop.checkout.application.port.out.CheckoutRepository;
import io.github.corobo.shop.checkout.domain.CheckoutNotFoundException;
import java.time.Clock;

/**
 * Cancels a checkout and stores it.
 */
public class CancelCheckoutService implements CancelCheckoutUseCase {

    private final CheckoutRepository checkouts;
    private final CheckoutEventPublisher events;
    private final Clock clock;

    public CancelCheckoutService(CheckoutRepository checkouts, CheckoutEventPublisher events, Clock clock) {
        this.checkouts = checkouts;
        this.events = events;
        this.clock = clock;
    }

    @Override
    public void cancel(CancelCheckoutCommand command) {
        var checkout = checkouts.findById(command.checkoutId())
                .orElseThrow(() -> new CheckoutNotFoundException(command.checkoutId()));
        checkout.cancel(command.reason(), clock.instant());
        checkouts.save(checkout);
        events.publish(checkout.pullEvents());
    }
}
