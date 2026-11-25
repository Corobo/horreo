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
import org.springframework.context.annotation.Import;

@DataJpaTest
@Import({TestcontainersConfiguration.class, PaymentPersistenceAdapter.class})
class PaymentPersistenceAdapterTest {

    @Autowired
    PaymentRepository payments;

    @Test
    void storesAndRestoresAPayment() {
        var payment = Payment.request(UUID.randomUUID(), 2400, Instant.now().truncatedTo(ChronoUnit.MICROS));
        payments.save(payment);

        assertThat(payments.findByOrder(payment.orderId())).get().usingRecursiveComparison().isEqualTo(payment);
    }
}
