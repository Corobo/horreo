package io.github.corobo.shop.orders.application.port.out;

import io.github.corobo.shop.orders.domain.OrderEvent;
import java.util.List;

/**
 * Hands the events recorded by an order over for publication, in the same transaction as the change.
 */
public interface OrderEventPublisher {

    void publish(List<OrderEvent> events);
}
