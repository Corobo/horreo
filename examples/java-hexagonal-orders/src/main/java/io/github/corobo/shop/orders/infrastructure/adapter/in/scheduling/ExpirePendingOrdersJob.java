package io.github.corobo.shop.orders.infrastructure.adapter.in.scheduling;

import io.github.corobo.shop.orders.application.port.in.command.ExpirePendingOrdersUseCase;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Cancels the orders whose payment window has expired.
 */
@Component
class ExpirePendingOrdersJob {

    private final ExpirePendingOrdersUseCase expirePendingOrders;

    ExpirePendingOrdersJob(ExpirePendingOrdersUseCase expirePendingOrders) {
        this.expirePendingOrders = expirePendingOrders;
    }

    @Scheduled(fixedDelayString = "${jobs.expire-pending-orders.fixed-delay:PT1M}")
    @SchedulerLock(name = "expire-pending-orders", lockAtMostFor = "PT5M")
    void run() {
        expirePendingOrders.expire();
    }
}
