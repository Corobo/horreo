package io.github.corobo.shop.payments.application.port.out;

import io.github.corobo.shop.payments.domain.Payment;
import java.util.Optional;
import java.util.UUID;

public interface PaymentRepository {

    Optional<Payment> findByOrder(UUID orderId);

    void save(Payment payment);
}
