package io.github.corobo.shop.checkout.application.usecase.command;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.corobo.shop.checkout.application.InMemoryCheckoutFulfilmentSagaRepository;
import io.github.corobo.shop.checkout.application.InMemoryCheckoutRepository;
import io.github.corobo.shop.checkout.application.RecordingFulfilmentCommandSender;
import io.github.corobo.shop.checkout.application.port.in.command.StartCheckoutFulfilmentCommand;
import io.github.corobo.shop.checkout.domain.Checkout;
import io.github.corobo.shop.checkout.domain.CheckoutFulfilmentSaga;
import io.github.corobo.shop.checkout.domain.CheckoutId;
import io.github.corobo.shop.checkout.domain.CheckoutLine;
import io.github.corobo.shop.checkout.domain.CheckoutNotFoundException;
import io.github.corobo.shop.checkout.domain.FulfilmentStep;
import io.github.corobo.shop.checkout.domain.Money;
import io.github.corobo.shop.checkout.domain.ReserveStock;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class StartCheckoutFulfilmentServiceTest {

    private final InMemoryCheckoutRepository checkouts = new InMemoryCheckoutRepository();
    private final InMemoryCheckoutFulfilmentSagaRepository fulfilments = new InMemoryCheckoutFulfilmentSagaRepository();
    private final RecordingFulfilmentCommandSender commands = new RecordingFulfilmentCommandSender();
    private final Clock clock = Clock.fixed(Instant.parse("2026-11-26T10:00:00Z"), ZoneOffset.UTC);
    private final StartCheckoutFulfilmentService service =
            new StartCheckoutFulfilmentService(checkouts, fulfilments, commands, clock);

    @Test
    void startsOnceAndAsksForTheStock() {
        var checkout = placed();

        service.start(new StartCheckoutFulfilmentCommand(checkout.id()));
        service.start(new StartCheckoutFulfilmentCommand(checkout.id()));

        assertThat(fulfilments.findByCheckoutId(checkout.id())).get().extracting(CheckoutFulfilmentSaga::step)
                .isEqualTo(FulfilmentStep.RESERVING_STOCK);
        assertThat(commands.sent()).singleElement().isInstanceOf(ReserveStock.class);
    }

    @Test
    void aCheckoutCancelledBeforeItStartsIsNotFulfilled() {
        var checkout = placed();
        checkout.cancel("Changed my mind", clock.instant());

        service.start(new StartCheckoutFulfilmentCommand(checkout.id()));

        assertThat(fulfilments.findByCheckoutId(checkout.id())).isEmpty();
        assertThat(commands.sent()).isEmpty();
    }

    @Test
    void failsForAnUnknownCheckout() {
        assertThatThrownBy(() -> service.start(new StartCheckoutFulfilmentCommand(CheckoutId.newId())))
                .isInstanceOf(CheckoutNotFoundException.class);
    }

    private Checkout placed() {
        var checkout = Checkout.place(CheckoutId.newId(), UUID.randomUUID(),
                List.of(new CheckoutLine(UUID.randomUUID(), 1, new Money(1200, "EUR"))), clock.instant());
        checkouts.save(checkout);
        checkout.pullEvents();
        return checkout;
    }
}
