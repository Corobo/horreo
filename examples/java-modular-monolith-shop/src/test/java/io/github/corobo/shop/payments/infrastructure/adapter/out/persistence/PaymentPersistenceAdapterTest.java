package io.github.corobo.shop.payments.infrastructure.adapter.out.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.corobo.shop.TestcontainersConfiguration;
import io.github.corobo.shop.payments.application.port.out.PaymentRepository;
import io.github.corobo.shop.payments.domain.Payment;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;

@DataJpaTest
@Import({TestcontainersConfiguration.class, PaymentPersistenceAdapter.class})
class PaymentPersistenceAdapterTest {

    @Autowired
    PaymentRepository payments;

    @Autowired
    TestEntityManager entityManager;

    @Test
    void storesAndRestoresAPayment() {
        var payment = Payment.request(UUID.randomUUID(), 2400, Instant.now().truncatedTo(ChronoUnit.MICROS));
        payments.save(payment);
        entityManager.flush();
        entityManager.clear();

        assertThat(payments.findByOrder(payment.orderId())).get().usingRecursiveComparison().isEqualTo(payment);
    }

    @Test
    void storesAPaymentOnlyWhenItsOrderHasNone() {
        var first = Payment.request(UUID.randomUUID(), 2400, Instant.now().truncatedTo(ChronoUnit.MICROS));
        var second = Payment.request(first.orderId(), 9999, first.requestedAt().plusSeconds(60));

        assertThat(payments.saveIfAbsent(first)).isTrue();
        assertThat(payments.saveIfAbsent(second)).isFalse();
        entityManager.flush();
        entityManager.clear();

        assertThat(payments.findByOrder(first.orderId())).get().usingRecursiveComparison().isEqualTo(first);
    }
}
