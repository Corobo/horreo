package io.github.corobo.shop.checkout.infrastructure.adapter.out.persistence;

import io.github.corobo.shop.checkout.application.port.out.CheckoutRepository;
import io.github.corobo.shop.checkout.domain.Checkout;
import io.github.corobo.shop.checkout.domain.CheckoutId;
import io.github.corobo.shop.checkout.infrastructure.adapter.out.eventstore.EventStore;
import java.util.Optional;
import org.springframework.stereotype.Component;

/**
 * Stores checkout aggregates as their events. Saving appends the new events to the checkout's stream and updates its
 * view; loading replays the stream.
 */
@Component
class CheckoutEventSourcedRepository implements CheckoutRepository {

    private static final String STREAM_TYPE = "Checkout";

    private final EventStore store;
    private final CheckoutProjector projector;

    CheckoutEventSourcedRepository(EventStore store, CheckoutProjector projector) {
        this.store = store;
        this.projector = projector;
    }

    @Override
    public void save(Checkout checkout) {
        var events = checkout.unsavedEvents();
        if (events.isEmpty()) {
            return;
        }
        store.append(STREAM_TYPE, checkout.id().value().toString(), checkout.version(),
                events.stream().map(CheckoutEventCodec::encode).toList());
        projector.project(events);
        checkout.markSaved();
    }

    @Override
    public Optional<Checkout> findById(CheckoutId id) {
        var history = store.load(STREAM_TYPE, id.value().toString());
        if (history.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(Checkout.restore(history.stream().map(CheckoutEventCodec::decode).toList()));
    }
}
