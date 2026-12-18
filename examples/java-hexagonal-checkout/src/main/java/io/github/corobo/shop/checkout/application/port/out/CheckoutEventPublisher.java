package io.github.corobo.shop.checkout.application.port.out;

import io.github.corobo.shop.checkout.domain.CheckoutEvent;
import java.util.List;

/**
 * Hands the events recorded by a checkout over for publication, in the same transaction as the change.
 */
public interface CheckoutEventPublisher {

    void publish(List<CheckoutEvent> events);
}
