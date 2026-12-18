package io.github.corobo.shop.checkout.application.usecase.command;

import io.github.corobo.shop.checkout.application.port.in.command.PlaceCheckoutCommand;
import io.github.corobo.shop.checkout.application.port.in.command.PlaceCheckoutUseCase;
import io.github.corobo.shop.checkout.application.port.out.CheckoutEventPublisher;
import io.github.corobo.shop.checkout.application.port.out.CheckoutRepository;
import io.github.corobo.shop.checkout.domain.Checkout;
import io.github.corobo.shop.checkout.domain.CheckoutId;
import java.time.Clock;

/**
 * Places a checkout and stores it.
 */
public class PlaceCheckoutService implements PlaceCheckoutUseCase {

    private final CheckoutRepository checkouts;
    private final CheckoutEventPublisher events;
    private final Clock clock;

    public PlaceCheckoutService(CheckoutRepository checkouts, CheckoutEventPublisher events, Clock clock) {
        this.checkouts = checkouts;
        this.events = events;
        this.clock = clock;
    }

    @Override
    public CheckoutId place(PlaceCheckoutCommand command) {
        var checkout = Checkout.place(CheckoutId.newId(), command.customerId(), command.lines(),
                clock.instant());
        checkouts.save(checkout);
        events.publish(checkout.pullEvents());
        return checkout.id();
    }
}
