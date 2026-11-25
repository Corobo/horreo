package io.github.corobo.shop.payments.infrastructure.adapter.in.rest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;

import io.github.corobo.shop.payments.application.port.in.GetPaymentUseCase;
import io.github.corobo.shop.payments.domain.Payment;
import io.github.corobo.shop.payments.domain.PaymentNotFoundException;
import java.time.Instant;
import java.util.UUID;
import io.github.corobo.shop.shared.security.SecurityConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

@WebMvcTest(PaymentController.class)
@Import(SecurityConfiguration.class)
class PaymentControllerTest {

    @Autowired
    MockMvcTester mvc;

    @MockitoBean
    GetPaymentUseCase getPayment;

    @Test
    void answersWithThePaymentOfTheOrder() {
        var orderId = UUID.randomUUID();
        given(getPayment.getByOrder(orderId))
                .willReturn(Payment.request(orderId, 2400, Instant.parse("2026-11-25T10:00:00Z")));

        assertThat(mvc.get().uri("/payments/{orderId}", orderId).with(jwt())).hasStatusOk()
                .bodyJson().extractingPath("$.amountCents").isEqualTo(2400);
    }

    @Test
    void answersNotFoundAsAProblem() {
        var orderId = UUID.randomUUID();
        given(getPayment.getByOrder(orderId)).willThrow(new PaymentNotFoundException(orderId));

        assertThat(mvc.get().uri("/payments/{orderId}", orderId).with(jwt())).hasStatus(HttpStatus.NOT_FOUND)
                .hasContentType(MediaType.APPLICATION_PROBLEM_JSON)
                .bodyJson().extractingPath("$.title").isEqualTo("Payment not found");
    }
}
