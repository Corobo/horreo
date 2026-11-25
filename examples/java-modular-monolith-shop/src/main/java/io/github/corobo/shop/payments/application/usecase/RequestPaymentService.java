package io.github.corobo.shop.payments.application.usecase;

import io.github.corobo.shop.payments.application.port.in.RequestPaymentUseCase;
import io.github.corobo.shop.payments.application.port.out.PaymentRepository;
import io.github.corobo.shop.payments.domain.Payment;
import java.time.Clock;
import java.util.UUID;

public class RequestPaymentService implements RequestPaymentUseCase {

    private final PaymentRepository payments;
    private final Clock clock;

    public RequestPaymentService(PaymentRepository payments, Clock clock) {
        this.payments = payments;
        this.clock = clock;
    }

    @Override
    public void request(UUID orderId, long amountCents) {
        if (payments.findByOrder(orderId).isPresent()) {
            return;
        }
        payments.save(Payment.request(orderId, amountCents, clock.instant()));
    }
}
