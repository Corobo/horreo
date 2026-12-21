package io.github.corobo.shop.payments.application.port.out;

import io.github.corobo.shop.payments.domain.Payment;
import java.util.Optional;
import java.util.UUID;

public interface PaymentRepository {

    Optional<Payment> findByOrder(UUID orderId);

    void save(Payment payment);

    /**
     * Stores the payment unless its order already has one, and says whether it stored it. Two calls at the same
     * time for the same order store one payment and neither fails.
     */
    boolean saveIfAbsent(Payment payment);
}
