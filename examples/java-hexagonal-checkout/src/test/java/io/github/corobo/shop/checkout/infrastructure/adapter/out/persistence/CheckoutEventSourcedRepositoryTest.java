package io.github.corobo.shop.checkout.infrastructure.adapter.out.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.corobo.shop.checkout.TestcontainersConfiguration;
import io.github.corobo.shop.checkout.application.port.out.CheckoutRepository;
import io.github.corobo.shop.checkout.domain.Checkout;
import io.github.corobo.shop.checkout.domain.CheckoutId;
import io.github.corobo.shop.checkout.domain.CheckoutLine;
import io.github.corobo.shop.checkout.domain.Money;
import io.github.corobo.shop.checkout.infrastructure.adapter.out.eventstore.EventStore;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.jdbc.core.simple.JdbcClient;

@DataJpaTest
@Import({TestcontainersConfiguration.class, EventStore.class, CheckoutEventSourcedRepository.class,
        CheckoutProjector.class})
class CheckoutEventSourcedRepositoryTest {

    private static final Instant NOW = Instant.now().truncatedTo(ChronoUnit.MICROS);

    @Autowired
    CheckoutRepository checkouts;

    @Autowired
    JdbcClient jdbc;

    @Autowired
    TestEntityManager entityManager;

    @Test
    void storesAndRestoresACheckout() {
        var checkout = newCheckout();

        checkouts.save(checkout);
        entityManager.flush();
        entityManager.clear();

        assertThat(checkouts.findById(checkout.id())).get().usingRecursiveComparison().ignoringFields("unpublished")
                .isEqualTo(checkout);
    }

    @Test
    void savingAgainAppendsOnlyTheNewEvents() {
        var checkout = newCheckout();
        checkouts.save(checkout);
        entityManager.flush();
        entityManager.clear();

        checkout.cancel("Changed my mind", NOW);
        checkouts.save(checkout);
        entityManager.flush();
        entityManager.clear();

        assertThat(checkouts.findById(checkout.id())).get().satisfies(stored -> {
            assertThat(stored.cancellationReason()).isEqualTo("Changed my mind");
            assertThat(stored.version()).isEqualTo(2);
        });
        assertThat(jdbc.sql("select type from stored_event where stream_id = :id order by version")
                .param("id", checkout.id().value().toString()).query(String.class).list())
                .containsExactly("CheckoutPlaced", "CheckoutCancelled");
    }

    @Test
    void refusesToAppendToAStreamThatChangedSinceItWasLoaded() {
        var checkout = newCheckout();
        checkouts.save(checkout);
        var first = checkouts.findById(checkout.id()).orElseThrow();
        var second = checkouts.findById(checkout.id()).orElseThrow();

        first.cancel("Changed my mind", NOW);
        checkouts.save(first);
        second.cancel("Found it cheaper", NOW);

        assertThatThrownBy(() -> checkouts.save(second)).isInstanceOf(OptimisticLockingFailureException.class);
    }

    @Test
    void aCheckoutWithNoEventsIsNotFound() {
        assertThat(checkouts.findById(CheckoutId.newId())).isEmpty();
    }

    private static Checkout newCheckout() {
        return Checkout.place(CheckoutId.newId(), UUID.randomUUID(), List.of(
                new CheckoutLine(UUID.randomUUID(), 2, new Money(1200, "EUR")),
                new CheckoutLine(UUID.randomUUID(), 1, new Money(450, "EUR"))), NOW);
    }
}
