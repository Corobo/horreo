package io.github.corobo.shop.checkout.infrastructure.adapter.out.messaging;

import io.github.corobo.shop.checkout.domain.ChargePayment;
import java.util.UUID;

/**
 * Payload of {@code io.github.corobo.shop.payments.charge-payment.v1}.
 */
record ChargePaymentV1(UUID checkoutId, UUID customerId, long amountMinor, String currency) {

    static ChargePaymentV1 from(ChargePayment command) {
        return new ChargePaymentV1(command.checkoutId().value(), command.customerId(), command.amount().amountMinor(),
                command.amount().currency());
    }
}
