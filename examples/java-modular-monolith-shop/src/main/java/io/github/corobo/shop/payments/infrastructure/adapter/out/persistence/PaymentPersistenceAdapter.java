package io.github.corobo.shop.payments.infrastructure.adapter.out.persistence;

import io.github.corobo.shop.payments.application.port.out.PaymentRepository;
import io.github.corobo.shop.payments.domain.Payment;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
class PaymentPersistenceAdapter implements PaymentRepository {

    private final PaymentJpaRepository payments;

    PaymentPersistenceAdapter(PaymentJpaRepository payments) {
        this.payments = payments;
    }

    @Override
    public Optional<Payment> findByOrder(UUID orderId) {
        return payments.findById(orderId).map(entity ->
                Payment.restore(entity.getOrderId(), entity.getAmountCents(), entity.getRequestedAt()));
    }

    @Override
    public void save(Payment payment) {
        var entity = payments.findById(payment.orderId()).orElseGet(PaymentEntity::new);
        entity.setOrderId(payment.orderId());
        entity.setAmountCents(payment.amountCents());
        entity.setRequestedAt(payment.requestedAt());
        payments.save(entity);
    }

    @Override
    public boolean saveIfAbsent(Payment payment) {
        return payments.insertIfAbsent(payment.orderId(), payment.amountCents(), payment.requestedAt()) == 1;
    }
}
