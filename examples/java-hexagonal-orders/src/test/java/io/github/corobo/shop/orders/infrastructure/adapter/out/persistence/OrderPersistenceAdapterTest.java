package io.github.corobo.shop.orders.infrastructure.adapter.out.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.corobo.shop.orders.TestcontainersConfiguration;
import io.github.corobo.shop.orders.application.port.out.OrderRepository;
import io.github.corobo.shop.orders.application.port.out.query.OrderViews;
import io.github.corobo.shop.orders.domain.CancellationReason;
import io.github.corobo.shop.orders.domain.CustomerId;
import io.github.corobo.shop.orders.domain.Order;
import io.github.corobo.shop.orders.domain.OrderId;
import io.github.corobo.shop.orders.domain.OrderLine;
import io.github.corobo.shop.orders.domain.OrderStatus;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;

@DataJpaTest
@Import({TestcontainersConfiguration.class, OrderPersistenceAdapter.class, OrderViewsAdapter.class})
class OrderPersistenceAdapterTest {

    private static final Instant NOW = Instant.now().truncatedTo(ChronoUnit.MICROS);

    @Autowired
    OrderRepository orders;

    @Autowired
    OrderViews views;

    @Autowired
    TestEntityManager entityManager;

    @Test
    void storesAndRestoresAnOrder() {
        var order = newOrder(NOW);

        orders.save(order);
        entityManager.flush();
        entityManager.clear();

        assertThat(orders.findById(order.id())).get().usingRecursiveComparison()
                .ignoringFields("events").isEqualTo(order);
    }

    @Test
    void savingAgainUpdatesTheStoredOrder() {
        var order = newOrder(NOW);
        orders.save(order);
        entityManager.flush();
        entityManager.clear();

        order.cancel(CancellationReason.CUSTOMER_REQUEST, NOW);
        orders.save(order);
        entityManager.flush();
        entityManager.clear();

        assertThat(orders.findById(order.id())).get().extracting(Order::status).isEqualTo(OrderStatus.CANCELLED);
    }

    @Test
    void findsTheIdsOfThePendingOrdersPlacedUpToAnInstantOldestFirst() {
        var limit = NOW.minus(Duration.ofMinutes(30));
        var old = newOrder(limit);
        var older = newOrder(NOW.minus(Duration.ofHours(2)));
        var recent = newOrder(limit.plusSeconds(1));
        var cancelled = newOrder(NOW.minus(Duration.ofHours(1)));
        cancelled.cancel(CancellationReason.CUSTOMER_REQUEST, NOW);
        List.of(old, older, recent, cancelled).forEach(orders::save);
        entityManager.flush();
        entityManager.clear();

        assertThat(views.findPendingPlacedUpTo(limit))
                .containsExactly(older.id().value(), old.id().value());
    }

    @Test
    void readsTheViewOfAnOrder() {
        var order = newOrder(NOW);
        orders.save(order);
        entityManager.flush();
        entityManager.clear();

        assertThat(views.findById(order.id().value())).get().satisfies(view -> {
            assertThat(view.status()).isEqualTo("PENDING");
            assertThat(view.totalCents()).isEqualTo(2850);
            assertThat(view.lines()).hasSize(2);
        });
    }

    private static Order newOrder(Instant placedAt) {
        return Order.place(OrderId.newId(), new CustomerId(UUID.randomUUID()),
                List.of(new OrderLine("MUG-1", 2, 1200), new OrderLine("TEA-7", 1, 450)), placedAt);
    }
}
