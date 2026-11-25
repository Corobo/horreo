package io.github.corobo.shop.payments.application.usecase;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.corobo.shop.payments.application.InMemoryPaymentRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class RequestPaymentServiceTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-11-25T10:00:00Z"), ZoneOffset.UTC);

    private final InMemoryPaymentRepository payments = new InMemoryPaymentRepository();
    private final RequestPaymentService service = new RequestPaymentService(payments, CLOCK);

    @Test
    void requestsThePaymentOfAnOrder() {
        var orderId = UUID.randomUUID();
        service.request(orderId, 2400);

        assertThat(payments.findByOrder(orderId)).get().satisfies(payment -> {
            assertThat(payment.amountCents()).isEqualTo(2400);
            assertThat(payment.requestedAt()).isEqualTo(CLOCK.instant());
        });
    }

    @Test
    void keepsTheFirstRequestWhenTheSameOrderArrivesAgain() {
        var orderId = UUID.randomUUID();
        service.request(orderId, 2400);
        service.request(orderId, 9999);

        assertThat(payments.findByOrder(orderId).orElseThrow().amountCents()).isEqualTo(2400);
    }
}
