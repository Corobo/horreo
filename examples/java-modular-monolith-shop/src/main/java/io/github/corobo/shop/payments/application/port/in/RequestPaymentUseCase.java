package io.github.corobo.shop.payments.application.port.in;

import java.util.UUID;

/**
 * Requests the payment of an order. Requesting it again for the same order changes nothing.
 */
public interface RequestPaymentUseCase {

    void request(UUID orderId, long amountCents);
}
