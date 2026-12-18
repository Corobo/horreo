package io.github.corobo.shop.checkout.application;

import io.github.corobo.shop.checkout.application.port.out.CheckoutEventPublisher;
import io.github.corobo.shop.checkout.domain.CheckoutEvent;
import java.util.ArrayList;
import java.util.List;

/**
 * Fake of {@link CheckoutEventPublisher} that records what was handed over.
 */
public class RecordingCheckoutEventPublisher implements CheckoutEventPublisher {

    private final List<CheckoutEvent> published = new ArrayList<>();

    @Override
    public void publish(List<CheckoutEvent> events) {
        published.addAll(events);
    }

    public List<CheckoutEvent> published() {
        return List.copyOf(published);
    }
}
