package io.github.corobo.shop.payments.infrastructure.adapter.in.rest;

import io.github.corobo.shop.payments.application.port.in.GetPaymentUseCase;
import io.github.corobo.shop.payments.infrastructure.adapter.in.rest.api.PaymentsApi;
import io.github.corobo.shop.payments.infrastructure.adapter.in.rest.model.PaymentResponse;
import java.time.ZoneOffset;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

/**
 * HTTP endpoints for payments, implementing the interface generated from the module's OpenAPI contract.
 */
@RestController
class PaymentController implements PaymentsApi {

    private final GetPaymentUseCase getPayment;

    PaymentController(GetPaymentUseCase getPayment) {
        this.getPayment = getPayment;
    }

    @Override
    public ResponseEntity<PaymentResponse> getPayment(UUID orderId) {
        var payment = getPayment.getByOrder(orderId);
        return ResponseEntity.ok(new PaymentResponse(payment.orderId(), payment.amountCents(),
                payment.requestedAt().atOffset(ZoneOffset.UTC)));
    }
}
