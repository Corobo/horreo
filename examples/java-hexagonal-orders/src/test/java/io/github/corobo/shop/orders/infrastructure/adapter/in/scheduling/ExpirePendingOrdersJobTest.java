package io.github.corobo.shop.orders.infrastructure.adapter.in.scheduling;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.CannotCreateTransactionException;

class ExpirePendingOrdersJobTest {

    @Test
    void goesOnWhenOneOrderFails() {
        var ids = List.of(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID());
        var expired = new ArrayList<UUID>();
        var job = new ExpirePendingOrdersJob(() -> ids, command -> {
            if (command.orderId().value().equals(ids.get(1))) {
                throw new IllegalStateException("This order cannot be expired");
            }
            expired.add(command.orderId().value());
        });

        job.run();

        assertThat(expired).containsExactly(ids.get(0), ids.get(2));
    }

    @Test
    void stopsWhenTheDatabaseCannotBeReached() {
        var ids = List.of(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID());
        var tried = new ArrayList<UUID>();
        var job = new ExpirePendingOrdersJob(() -> ids, command -> {
            tried.add(command.orderId().value());
            if (command.orderId().value().equals(ids.get(1))) {
                throw new CannotCreateTransactionException("Could not open JPA EntityManager for transaction");
            }
        });

        job.run();

        assertThat(tried).containsExactly(ids.get(0), ids.get(1));
    }
}
