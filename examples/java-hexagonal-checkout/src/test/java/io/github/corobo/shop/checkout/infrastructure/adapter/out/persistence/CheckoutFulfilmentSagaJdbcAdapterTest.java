package io.github.corobo.shop.checkout.infrastructure.adapter.out.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.corobo.shop.checkout.TestcontainersConfiguration;
import io.github.corobo.shop.checkout.application.port.out.CheckoutFulfilmentSagaRepository;
import io.github.corobo.shop.checkout.domain.Checkout;
import io.github.corobo.shop.checkout.domain.CheckoutFulfilmentSaga;
import io.github.corobo.shop.checkout.domain.CheckoutId;
import io.github.corobo.shop.checkout.domain.CheckoutLine;
import io.github.corobo.shop.checkout.domain.FulfilmentStep;
import io.github.corobo.shop.checkout.domain.Money;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.OptimisticLockingFailureException;

@DataJpaTest
@Import({TestcontainersConfiguration.class, CheckoutFulfilmentSagaJdbcAdapter.class})
class CheckoutFulfilmentSagaJdbcAdapterTest {

    private static final Instant NOW = Instant.now().truncatedTo(ChronoUnit.MICROS);

    @Autowired
    CheckoutFulfilmentSagaRepository fulfilments;

    @Test
    void storesAndRestoresAFulfilment() {
        var fulfilment = CheckoutFulfilmentSaga.start(newCheckout(), NOW);

        fulfilments.save(fulfilment);

        assertThat(fulfilments.findByCheckoutId(fulfilment.checkoutId())).get().usingRecursiveComparison()
                .ignoringFields("commands", "version").isEqualTo(fulfilment);
    }

    @Test
    void savingAMovedFulfilmentStoresItsStep() {
        var fulfilment = CheckoutFulfilmentSaga.start(newCheckout(), NOW);
        fulfilments.save(fulfilment);
        var loaded = fulfilments.findByCheckoutId(fulfilment.checkoutId()).orElseThrow();

        loaded.stockReserved(NOW);
        fulfilments.save(loaded);

        assertThat(fulfilments.findByCheckoutId(fulfilment.checkoutId())).get().satisfies(stored -> {
            assertThat(stored.step()).isEqualTo(FulfilmentStep.CHARGING_PAYMENT);
            assertThat(stored.version()).isEqualTo(2);
        });
    }

    @Test
    void refusesToSaveAFulfilmentThatChangedSinceItWasLoaded() {
        var fulfilment = CheckoutFulfilmentSaga.start(newCheckout(), NOW);
        fulfilments.save(fulfilment);
        var first = fulfilments.findByCheckoutId(fulfilment.checkoutId()).orElseThrow();
        var second = fulfilments.findByCheckoutId(fulfilment.checkoutId()).orElseThrow();
        first.stockReserved(NOW);
        fulfilments.save(first);

        second.stockUnavailable(NOW);

        assertThatThrownBy(() -> fulfilments.save(second)).isInstanceOf(OptimisticLockingFailureException.class);
    }

    private static Checkout newCheckout() {
        return Checkout.place(CheckoutId.newId(), UUID.randomUUID(),
                List.of(new CheckoutLine(UUID.randomUUID(), 2, new Money(1200, "EUR"))), NOW);
    }
}
