package io.github.corobo.shop.checkout.application.usecase.command;

import io.github.corobo.shop.checkout.application.port.in.command.StartCheckoutFulfilmentCommand;
import io.github.corobo.shop.checkout.application.port.in.command.StartCheckoutFulfilmentUseCase;
import io.github.corobo.shop.checkout.application.port.out.CheckoutFulfilmentSagaRepository;
import io.github.corobo.shop.checkout.application.port.out.CheckoutRepository;
import io.github.corobo.shop.checkout.application.port.out.FulfilmentCommandSender;
import io.github.corobo.shop.checkout.domain.CheckoutFulfilmentSaga;
import io.github.corobo.shop.checkout.domain.CheckoutNotFoundException;
import java.time.Clock;

/**
 * Starts the fulfilment of a placed checkout, once. A checkout cancelled before it starts is not fulfilled.
 */
public class StartCheckoutFulfilmentService implements StartCheckoutFulfilmentUseCase {

    private final CheckoutRepository checkouts;
    private final CheckoutFulfilmentSagaRepository fulfilments;
    private final FulfilmentCommandSender commands;
    private final Clock clock;

    public StartCheckoutFulfilmentService(CheckoutRepository checkouts, CheckoutFulfilmentSagaRepository fulfilments,
            FulfilmentCommandSender commands, Clock clock) {
        this.checkouts = checkouts;
        this.fulfilments = fulfilments;
        this.commands = commands;
        this.clock = clock;
    }

    @Override
    public void start(StartCheckoutFulfilmentCommand command) {
        if (fulfilments.findByCheckoutId(command.checkoutId()).isPresent()) {
            return;
        }
        var checkout = checkouts.findById(command.checkoutId())
                .orElseThrow(() -> new CheckoutNotFoundException(command.checkoutId()));
        if (checkout.cancelled()) {
            return;
        }
        var fulfilment = CheckoutFulfilmentSaga.start(checkout, clock.instant());
        fulfilments.save(fulfilment);
        commands.send(fulfilment.pullCommands());
    }
}
