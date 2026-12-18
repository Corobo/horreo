package io.github.corobo.shop.checkout.application;

import io.github.corobo.shop.checkout.application.port.out.CheckoutFulfilmentSagaRepository;
import io.github.corobo.shop.checkout.domain.CheckoutFulfilmentSaga;
import io.github.corobo.shop.checkout.domain.CheckoutId;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Fake of {@link CheckoutFulfilmentSagaRepository} for use case tests.
 */
public class InMemoryCheckoutFulfilmentSagaRepository implements CheckoutFulfilmentSagaRepository {

    private final Map<CheckoutId, CheckoutFulfilmentSaga> fulfilments = new LinkedHashMap<>();

    @Override
    public void save(CheckoutFulfilmentSaga fulfilment) {
        fulfilments.put(fulfilment.checkoutId(), fulfilment);
    }

    @Override
    public Optional<CheckoutFulfilmentSaga> findByCheckoutId(CheckoutId checkoutId) {
        return Optional.ofNullable(fulfilments.get(checkoutId));
    }
}
