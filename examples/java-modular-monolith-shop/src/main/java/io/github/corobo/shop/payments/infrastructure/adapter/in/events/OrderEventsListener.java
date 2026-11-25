package io.github.corobo.shop.payments.infrastructure.adapter.in.events;

import io.github.corobo.shop.orders.OrderPlaced;
import io.github.corobo.shop.payments.application.port.in.RequestPaymentUseCase;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * Reacts to the public events of the orders module.
 */
@Component
class OrderEventsListener {

    private final RequestPaymentUseCase requestPayment;

    OrderEventsListener(RequestPaymentUseCase requestPayment) {
        this.requestPayment = requestPayment;
    }

    @ApplicationModuleListener
    void on(OrderPlaced event) {
        requestPayment.request(event.orderId(), event.totalCents());
    }
}
