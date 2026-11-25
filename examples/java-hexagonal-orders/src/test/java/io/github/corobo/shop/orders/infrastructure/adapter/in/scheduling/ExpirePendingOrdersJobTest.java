package io.github.corobo.shop.orders.infrastructure.adapter.in.scheduling;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class ExpirePendingOrdersJobTest {

    @Test
    void startsTheUseCase() {
        var calls = new AtomicInteger();
        new ExpirePendingOrdersJob(calls::incrementAndGet).run();

        assertThat(calls).hasValue(1);
    }
}
