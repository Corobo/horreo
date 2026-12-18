package io.github.corobo.shop.checkout.application.usecase.command;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.corobo.shop.checkout.application.InMemoryCheckoutRepository;
import io.github.corobo.shop.checkout.application.RecordingCheckoutEventPublisher;
import io.github.corobo.shop.checkout.application.port.in.command.CancelCheckoutCommand;
import io.github.corobo.shop.checkout.domain.Checkout;
import io.github.corobo.shop.checkout.domain.CheckoutCancelled;
import io.github.corobo.shop.checkout.domain.CheckoutId;
import io.github.corobo.shop.checkout.domain.CheckoutLine;
import io.github.corobo.shop.checkout.domain.CheckoutNotFoundException;
import io.github.corobo.shop.checkout.domain.Money;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class CancelCheckoutServiceTest {

    private final InMemoryCheckoutRepository checkouts = new InMemoryCheckoutRepository();
    private final RecordingCheckoutEventPublisher events = new RecordingCheckoutEventPublisher();
    private final Clock clock = Clock.fixed(Instant.parse("2026-01-10T10:00:00Z"), ZoneOffset.UTC);
    private final CancelCheckoutService service = new CancelCheckoutService(checkouts, events, clock);

    @Test
    void cancelsAnExistingCheckout() {
        var checkout = Checkout.place(CheckoutId.newId(), UUID.randomUUID(),
                List.of(new CheckoutLine(UUID.randomUUID(), 1, new Money(1200, "EUR"))), clock.instant());
        checkouts.save(checkout);
        checkout.pullEvents();

        service.cancel(new CancelCheckoutCommand(checkout.id(), "Changed my mind"));

        assertThat(checkouts.findById(checkout.id())).get().extracting(Checkout::cancellationReason)
                .isEqualTo("Changed my mind");
        assertThat(events.published()).singleElement().isInstanceOf(CheckoutCancelled.class);
    }

    @Test
    void failsForAnUnknownCheckout() {
        assertThatThrownBy(() -> service.cancel(new CancelCheckoutCommand(CheckoutId.newId(), "Changed my mind")))
                .isInstanceOf(CheckoutNotFoundException.class);
    }
}
