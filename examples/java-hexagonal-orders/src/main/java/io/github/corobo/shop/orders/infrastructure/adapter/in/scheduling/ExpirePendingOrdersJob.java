package io.github.corobo.shop.orders.infrastructure.adapter.in.scheduling;

import io.github.corobo.shop.orders.application.port.in.command.ExpireOrderCommand;
import io.github.corobo.shop.orders.application.port.in.command.ExpireOrderUseCase;
import io.github.corobo.shop.orders.application.port.in.query.FindExpiredOrdersQuery;
import io.github.corobo.shop.orders.domain.OrderId;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.CannotCreateTransactionException;

/**
 * Cancels the orders whose payment window has expired, each in its own transaction.
 */
@Component
class ExpirePendingOrdersJob {

    private static final Logger log = LoggerFactory.getLogger(ExpirePendingOrdersJob.class);

    private final FindExpiredOrdersQuery expiredOrders;
    private final ExpireOrderUseCase expireOrder;

    ExpirePendingOrdersJob(FindExpiredOrdersQuery expiredOrders, ExpireOrderUseCase expireOrder) {
        this.expiredOrders = expiredOrders;
        this.expireOrder = expireOrder;
    }

    @Scheduled(fixedDelayString = "${jobs.expire-pending-orders.fixed-delay:PT1M}",
            initialDelayString = "${jobs.initial-delay:PT0S}")
    @SchedulerLock(name = "expire-pending-orders", lockAtMostFor = "PT5M")
    void run() {
        for (var id : expiredOrders.find()) {
            try {
                expireOrder.expire(new ExpireOrderCommand(new OrderId(id)));
            } catch (CannotCreateTransactionException exception) {
                log.error("Could not reach the database to expire order {}; the run ends here", id, exception);
                return;
            } catch (RuntimeException exception) {
                log.error("Could not expire order {}; the next run tries it again", id, exception);
            }
        }
    }
}
