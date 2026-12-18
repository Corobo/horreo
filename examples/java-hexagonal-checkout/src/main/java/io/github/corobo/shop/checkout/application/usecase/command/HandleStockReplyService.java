package io.github.corobo.shop.checkout.application.usecase.command;

import io.github.corobo.shop.checkout.application.port.in.command.HandleStockReplyUseCase;
import io.github.corobo.shop.checkout.application.port.in.command.StockReplyCommand;
import io.github.corobo.shop.checkout.application.port.out.CheckoutEventPublisher;
import io.github.corobo.shop.checkout.application.port.out.CheckoutFulfilmentSagaRepository;
import io.github.corobo.shop.checkout.application.port.out.CheckoutRepository;
import io.github.corobo.shop.checkout.application.port.out.FulfilmentCommandSender;
import io.github.corobo.shop.checkout.domain.CheckoutNotFoundException;
import io.github.corobo.shop.checkout.domain.FulfilmentStep;
import java.time.Clock;

/**
 * Applies the answer of the inventory to the fulfilment of a checkout, sends what it asks for next and cancels the
 * checkout if the fulfilment failed. A reply that does not fit the current step, or for a checkout this service is not
 * fulfilling, changes nothing.
 */
public class HandleStockReplyService implements HandleStockReplyUseCase {

    static final String STOCK_UNAVAILABLE = "Stock unavailable";

    private final CheckoutFulfilmentSagaRepository fulfilments;
    private final FulfilmentCommandSender commands;
    private final CheckoutRepository checkouts;
    private final CheckoutEventPublisher events;
    private final Clock clock;

    public HandleStockReplyService(CheckoutFulfilmentSagaRepository fulfilments, FulfilmentCommandSender commands,
            CheckoutRepository checkouts, CheckoutEventPublisher events, Clock clock) {
        this.fulfilments = fulfilments;
        this.commands = commands;
        this.checkouts = checkouts;
        this.events = events;
        this.clock = clock;
    }

    @Override
    public void handle(StockReplyCommand command) {
        var found = fulfilments.findByCheckoutId(command.checkoutId());
        if (found.isEmpty()) {
            return;
        }
        var fulfilment = found.get();
        var now = clock.instant();
        var applied = command.reserved() ? fulfilment.stockReserved(now) : fulfilment.stockUnavailable(now);
        if (!applied) {
            return;
        }
        fulfilments.save(fulfilment);
        commands.send(fulfilment.pullCommands());
        if (fulfilment.step() == FulfilmentStep.CANCELLED) {
            var checkout = checkouts.findById(command.checkoutId())
                    .orElseThrow(() -> new CheckoutNotFoundException(command.checkoutId()));
            if (!checkout.cancelled()) {
                checkout.cancel(STOCK_UNAVAILABLE, now);
                checkouts.save(checkout);
                events.publish(checkout.pullEvents());
            }
        }
    }
}
