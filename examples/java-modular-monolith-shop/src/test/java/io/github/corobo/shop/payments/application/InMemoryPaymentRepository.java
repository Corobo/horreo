package io.github.corobo.shop.payments.application;

import io.github.corobo.shop.payments.application.port.out.PaymentRepository;
import io.github.corobo.shop.payments.domain.Payment;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public class InMemoryPaymentRepository implements PaymentRepository {

    private final Map<UUID, Payment> payments = new HashMap<>();

    @Override
    public Optional<Payment> findByOrder(UUID orderId) {
        return Optional.ofNullable(payments.get(orderId));
    }

    @Override
    public void save(Payment payment) {
        payments.put(payment.orderId(), payment);
    }

    @Override
    public boolean saveIfAbsent(Payment payment) {
        return payments.putIfAbsent(payment.orderId(), payment) == null;
    }
}
