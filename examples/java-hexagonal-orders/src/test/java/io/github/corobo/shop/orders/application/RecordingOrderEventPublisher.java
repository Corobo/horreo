package io.github.corobo.shop.orders.application;

import io.github.corobo.shop.orders.application.port.out.OrderEventPublisher;
import io.github.corobo.shop.orders.domain.OrderEvent;
import java.util.ArrayList;
import java.util.List;

/**
 * Fake of {@link OrderEventPublisher} for use case tests: it keeps what was published.
 */
public class RecordingOrderEventPublisher implements OrderEventPublisher {

    private final List<OrderEvent> published = new ArrayList<>();

    @Override
    public void publish(List<OrderEvent> events) {
        published.addAll(events);
    }

    public List<OrderEvent> published() {
        return List.copyOf(published);
    }
}
