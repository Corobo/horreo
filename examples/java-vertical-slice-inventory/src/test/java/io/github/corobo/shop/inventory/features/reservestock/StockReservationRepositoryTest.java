package io.github.corobo.shop.inventory.features.reservestock;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.corobo.shop.inventory.TestcontainersConfiguration;
import io.github.corobo.shop.inventory.features.reservestock.StockReservation.Outcome;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;

@DataJpaTest
@Import(TestcontainersConfiguration.class)
class StockReservationRepositoryTest {

    @Autowired
    StockReservationRepository reservations;

    @Autowired
    TestEntityManager entityManager;

    @Test
    void storesAndLoadsAReservation() {
        var decidedAt = Instant.now().truncatedTo(ChronoUnit.MICROS);
        var reservation = new StockReservation(UUID.randomUUID(), Outcome.REJECTED, decidedAt);
        reservations.saveAndFlush(reservation);
        entityManager.clear();

        assertThat(reservations.findById(reservation.getOrderId())).get().satisfies(loaded -> {
            assertThat(loaded.getOutcome()).isEqualTo(Outcome.REJECTED);
            assertThat(loaded.getDecidedAt()).isEqualTo(decidedAt);
        });
    }
}
