package io.github.corobo.shop.payments.application.usecase;

import io.github.corobo.shop.payments.application.port.in.GetPaymentUseCase;
import io.github.corobo.shop.payments.application.port.out.PaymentRepository;
import io.github.corobo.shop.payments.domain.Payment;
import io.github.corobo.shop.payments.domain.PaymentNotFoundException;
import java.util.UUID;

public class GetPaymentService implements GetPaymentUseCase {

    private final PaymentRepository payments;

    public GetPaymentService(PaymentRepository payments) {
        this.payments = payments;
    }

    @Override
    public Payment getByOrder(UUID orderId) {
        return payments.findByOrder(orderId).orElseThrow(() -> new PaymentNotFoundException(orderId));
    }
}
