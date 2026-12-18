package io.github.corobo.shop.checkout.application.usecase.command;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.corobo.shop.checkout.application.InMemoryCheckoutRepository;
import io.github.corobo.shop.checkout.application.RecordingCheckoutEventPublisher;
import io.github.corobo.shop.checkout.application.port.in.command.PlaceCheckoutCommand;
import io.github.corobo.shop.checkout.domain.CheckoutLine;
import io.github.corobo.shop.checkout.domain.CheckoutPlaced;
import io.github.corobo.shop.checkout.domain.Money;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class PlaceCheckoutServiceTest {

    private final InMemoryCheckoutRepository checkouts = new InMemoryCheckoutRepository();
    private final RecordingCheckoutEventPublisher events = new RecordingCheckoutEventPublisher();
    private final Clock clock = Clock.fixed(Instant.parse("2026-01-10T10:00:00Z"), ZoneOffset.UTC);
    private final PlaceCheckoutService service = new PlaceCheckoutService(checkouts, events, clock);

    @Test
    void placesAndStoresACheckout() {
        var customer = UUID.randomUUID();
        var line = new CheckoutLine(UUID.randomUUID(), 2, new Money(1200, "EUR"));

        var id = service.place(new PlaceCheckoutCommand(customer, List.of(line)));

        assertThat(checkouts.findById(id)).get().satisfies(checkout -> {
            assertThat(checkout.customerId()).isEqualTo(customer);
            assertThat(checkout.lines()).containsExactly(line);
            assertThat(checkout.cancelled()).isFalse();
        });
        assertThat(events.published()).singleElement().isInstanceOfSatisfying(CheckoutPlaced.class,
                placed -> assertThat(placed.occurredAt()).isEqualTo(clock.instant()));
    }
}
