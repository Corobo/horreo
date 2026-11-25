package io.github.corobo.shop.payments.domain;

import java.util.UUID;

public class PaymentNotFoundException extends RuntimeException {

    public PaymentNotFoundException(UUID orderId) {
        super("No payment was requested for order %s".formatted(orderId));
    }
}
