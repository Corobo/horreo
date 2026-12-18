package io.github.corobo.shop.checkout.application.port.out;

import io.github.corobo.shop.checkout.domain.Checkout;
import io.github.corobo.shop.checkout.domain.CheckoutId;
import java.util.Optional;

/**
 * Stores and loads checkout aggregates.
 */
public interface CheckoutRepository {

    void save(Checkout checkout);

    Optional<Checkout> findById(CheckoutId id);
}
