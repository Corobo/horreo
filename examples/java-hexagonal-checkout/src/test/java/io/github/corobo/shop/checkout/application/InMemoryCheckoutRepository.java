package io.github.corobo.shop.checkout.application;

import io.github.corobo.shop.checkout.application.port.out.CheckoutRepository;
import io.github.corobo.shop.checkout.domain.Checkout;
import io.github.corobo.shop.checkout.domain.CheckoutId;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Fake of {@link CheckoutRepository} for use case tests.
 */
public class InMemoryCheckoutRepository implements CheckoutRepository {

    private final Map<CheckoutId, Checkout> checkouts = new LinkedHashMap<>();

    @Override
    public void save(Checkout checkout) {
        checkouts.put(checkout.id(), checkout);
    }

    @Override
    public Optional<Checkout> findById(CheckoutId id) {
        return Optional.ofNullable(checkouts.get(id));
    }
}
