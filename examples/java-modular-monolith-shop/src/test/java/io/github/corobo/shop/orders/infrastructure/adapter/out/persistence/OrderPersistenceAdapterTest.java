package io.github.corobo.shop.orders.infrastructure.adapter.out.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.corobo.shop.TestcontainersConfiguration;
import io.github.corobo.shop.orders.application.port.out.OrderRepository;
import io.github.corobo.shop.orders.domain.Order;
import io.github.corobo.shop.orders.domain.OrderId;
import io.github.corobo.shop.orders.domain.OrderLine;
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
@Import({TestcontainersConfiguration.class, OrderPersistenceAdapter.class})
class OrderPersistenceAdapterTest {

    @Autowired
    OrderRepository orders;

    @Autowired
    TestEntityManager entityManager;

    @Test
    void storesAndRestoresAnOrder() {
        var order = Order.place(OrderId.newId(), UUID.randomUUID(),
                List.of(new OrderLine("MUG-1", 2, 1200), new OrderLine("PEN-1", 3, 150)),
                Instant.now().truncatedTo(ChronoUnit.MICROS));
        orders.save(order);
        entityManager.flush();
        entityManager.clear();

        assertThat(orders.findById(order.id())).get().usingRecursiveComparison().isEqualTo(order);
    }

    @Test
    void findsNothingForAnUnknownId() {
        assertThat(orders.findById(OrderId.newId())).isEmpty();
    }
}
