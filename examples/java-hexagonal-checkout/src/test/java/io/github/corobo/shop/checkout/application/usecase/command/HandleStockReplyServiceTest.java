package io.github.corobo.shop.checkout.application.usecase.command;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.corobo.shop.checkout.application.InMemoryCheckoutFulfilmentSagaRepository;
import io.github.corobo.shop.checkout.application.InMemoryCheckoutRepository;
import io.github.corobo.shop.checkout.application.RecordingCheckoutEventPublisher;
import io.github.corobo.shop.checkout.application.RecordingFulfilmentCommandSender;
import io.github.corobo.shop.checkout.application.port.in.command.StockReplyCommand;
import io.github.corobo.shop.checkout.domain.ChargePayment;
import io.github.corobo.shop.checkout.domain.Checkout;
import io.github.corobo.shop.checkout.domain.CheckoutCancelled;
import io.github.corobo.shop.checkout.domain.CheckoutFulfilmentSaga;
import io.github.corobo.shop.checkout.domain.CheckoutId;
import io.github.corobo.shop.checkout.domain.CheckoutLine;
import io.github.corobo.shop.checkout.domain.FulfilmentStep;
import io.github.corobo.shop.checkout.domain.Money;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class HandleStockReplyServiceTest {

    private final InMemoryCheckoutRepository checkouts = new InMemoryCheckoutRepository();
    private final InMemoryCheckoutFulfilmentSagaRepository fulfilments = new InMemoryCheckoutFulfilmentSagaRepository();
    private final RecordingFulfilmentCommandSender commands = new RecordingFulfilmentCommandSender();
    private final RecordingCheckoutEventPublisher events = new RecordingCheckoutEventPublisher();
    private final Clock clock = Clock.fixed(Instant.parse("2026-11-26T10:00:00Z"), ZoneOffset.UTC);
    private final HandleStockReplyService service =
            new HandleStockReplyService(fulfilments, commands, checkouts, events, clock);

    @Test
    void reservedStockAsksForThePayment() {
        var checkout = reservingStock();

        service.handle(new StockReplyCommand(checkout.id(), true));

        assertThat(fulfilments.findByCheckoutId(checkout.id())).get().extracting(CheckoutFulfilmentSaga::step)
                .isEqualTo(FulfilmentStep.CHARGING_PAYMENT);
        assertThat(commands.sent()).singleElement().isInstanceOf(ChargePayment.class);
        assertThat(events.published()).isEmpty();
    }

    @Test
    void unavailableStockCancelsTheCheckout() {
        var checkout = reservingStock();

        service.handle(new StockReplyCommand(checkout.id(), false));

        assertThat(commands.sent()).isEmpty();
        assertThat(checkouts.findById(checkout.id())).get().extracting(Checkout::cancellationReason)
                .isEqualTo(HandleStockReplyService.STOCK_UNAVAILABLE);
        assertThat(events.published()).singleElement().isInstanceOf(CheckoutCancelled.class);
    }

    @Test
    void aSecondReplyChangesNothing() {
        var checkout = reservingStock();
        service.handle(new StockReplyCommand(checkout.id(), true));

        service.handle(new StockReplyCommand(checkout.id(), false));

        assertThat(commands.sent()).hasSize(1);
        assertThat(events.published()).isEmpty();
    }

    @Test
    void aCheckoutAlreadyCancelledIsNotCancelledAgain() {
        var checkout = reservingStock();
        checkout.cancel("Changed my mind", clock.instant());
        checkout.pullEvents();

        service.handle(new StockReplyCommand(checkout.id(), false));

        assertThat(checkouts.findById(checkout.id())).get().extracting(Checkout::cancellationReason)
                .isEqualTo("Changed my mind");
        assertThat(events.published()).isEmpty();
    }

    @Test
    void aReplyForACheckoutThisServiceIsNotFulfillingIsIgnored() {
        service.handle(new StockReplyCommand(CheckoutId.newId(), true));

        assertThat(commands.sent()).isEmpty();
    }

    private Checkout reservingStock() {
        var checkout = Checkout.place(CheckoutId.newId(), UUID.randomUUID(),
                List.of(new CheckoutLine(UUID.randomUUID(), 1, new Money(1200, "EUR"))), clock.instant());
        checkouts.save(checkout);
        checkout.pullEvents();
        var fulfilment = CheckoutFulfilmentSaga.start(checkout, clock.instant());
        fulfilment.pullCommands();
        fulfilments.save(fulfilment);
        return checkout;
    }
}
