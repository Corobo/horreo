package io.github.corobo.shop.checkout.application.port.out;

import io.github.corobo.shop.checkout.domain.CheckoutFulfilmentSaga;
import io.github.corobo.shop.checkout.domain.CheckoutId;
import java.util.Optional;

/**
 * Stores the state of each checkout's fulfilment. Saving fails if the stored state changed since it was loaded.
 */
public interface CheckoutFulfilmentSagaRepository {

    void save(CheckoutFulfilmentSaga fulfilment);

    Optional<CheckoutFulfilmentSaga> findByCheckoutId(CheckoutId checkoutId);
}
