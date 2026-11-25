package io.github.corobo.shop.payments.application.port.in;

import io.github.corobo.shop.payments.domain.Payment;
import java.util.UUID;

public interface GetPaymentUseCase {

    Payment getByOrder(UUID orderId);
}
