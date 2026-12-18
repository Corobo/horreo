package io.github.corobo.shop.checkout.application.usecase.command;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.corobo.shop.checkout.application.InMemoryCheckoutFulfilmentSagaRepository;
import io.github.corobo.shop.checkout.application.InMemoryCheckoutRepository;
import io.github.corobo.shop.checkout.application.RecordingCheckoutEventPublisher;
import io.github.corobo.shop.checkout.application.RecordingFulfilmentCommandSender;
import io.github.corobo.shop.checkout.application.port.in.command.PaymentReplyCommand;
import io.github.corobo.shop.checkout.domain.Checkout;
import io.github.corobo.shop.checkout.domain.CheckoutCancelled;
import io.github.corobo.shop.checkout.domain.CheckoutFulfilmentSaga;
import io.github.corobo.shop.checkout.domain.CheckoutId;
import io.github.corobo.shop.checkout.domain.CheckoutLine;
import io.github.corobo.shop.checkout.domain.FulfilmentStep;
import io.github.corobo.shop.checkout.domain.Money;
import io.github.corobo.shop.checkout.domain.ReleaseStock;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class HandlePaymentReplyServiceTest {

    private final InMemoryCheckoutRepository checkouts = new InMemoryCheckoutRepository();
    private final InMemoryCheckoutFulfilmentSagaRepository fulfilments = new InMemoryCheckoutFulfilmentSagaRepository();
    private final RecordingFulfilmentCommandSender commands = new RecordingFulfilmentCommandSender();
    private final RecordingCheckoutEventPublisher events = new RecordingCheckoutEventPublisher();
    private final Clock clock = Clock.fixed(Instant.parse("2026-11-26T10:00:00Z"), ZoneOffset.UTC);
    private final HandlePaymentReplyService service =
            new HandlePaymentReplyService(fulfilments, commands, checkouts, events, clock);

    @Test
    void aDeclinedPaymentReleasesTheStockAndCancelsTheCheckout() {
        var checkout = chargingPayment();

        service.handle(new PaymentReplyCommand(checkout.id(), false));

        assertThat(commands.sent()).containsExactly(new ReleaseStock(checkout.id()));
        assertThat(checkouts.findById(checkout.id())).get().extracting(Checkout::cancellationReason)
                .isEqualTo(HandlePaymentReplyService.PAYMENT_DECLINED);
        assertThat(events.published()).singleElement().isInstanceOf(CheckoutCancelled.class);
    }

    @Test
    void aSecondDeclineChangesNothing() {
        var checkout = chargingPayment();
        service.handle(new PaymentReplyCommand(checkout.id(), false));

        service.handle(new PaymentReplyCommand(checkout.id(), false));

        assertThat(commands.sent()).hasSize(1);
        assertThat(events.published()).hasSize(1);
    }

    @Test
    void aChargedPaymentCompletesWithoutTouchingTheCheckout() {
        var checkout = chargingPayment();

        service.handle(new PaymentReplyCommand(checkout.id(), true));

        assertThat(fulfilments.findByCheckoutId(checkout.id())).get().extracting(CheckoutFulfilmentSaga::step)
                .isEqualTo(FulfilmentStep.COMPLETED);
        assertThat(commands.sent()).isEmpty();
        assertThat(checkouts.findById(checkout.id())).get().extracting(Checkout::cancelled).isEqualTo(false);
    }

    @Test
    void aReplyForACheckoutThisServiceIsNotFulfillingIsIgnored() {
        service.handle(new PaymentReplyCommand(CheckoutId.newId(), true));

        assertThat(commands.sent()).isEmpty();
    }

    private Checkout chargingPayment() {
        var checkout = Checkout.place(CheckoutId.newId(), UUID.randomUUID(),
                List.of(new CheckoutLine(UUID.randomUUID(), 1, new Money(1200, "EUR"))), clock.instant());
        checkouts.save(checkout);
        checkout.pullEvents();
        var fulfilment = CheckoutFulfilmentSaga.start(checkout, clock.instant());
        fulfilment.stockReserved(clock.instant());
        fulfilment.pullCommands();
        fulfilments.save(fulfilment);
        return checkout;
    }
}
