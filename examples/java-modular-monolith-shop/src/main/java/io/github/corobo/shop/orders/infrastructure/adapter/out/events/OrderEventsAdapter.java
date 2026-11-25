package io.github.corobo.shop.orders.infrastructure.adapter.out.events;

import io.github.corobo.shop.orders.OrderPlaced;
import io.github.corobo.shop.orders.application.port.out.OrderEvents;
import io.github.corobo.shop.orders.domain.Order;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

/**
 * Publishes the module's public events to the other modules.
 */
@Component
class OrderEventsAdapter implements OrderEvents {

    private final ApplicationEventPublisher events;

    OrderEventsAdapter(ApplicationEventPublisher events) {
        this.events = events;
    }

    @Override
    public void placed(Order order) {
        events.publishEvent(
                new OrderPlaced(order.id().value(), order.customerId(), order.totalCents(), order.placedAt()));
    }
}
