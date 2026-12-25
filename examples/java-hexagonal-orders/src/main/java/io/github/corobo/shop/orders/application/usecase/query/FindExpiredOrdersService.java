package io.github.corobo.shop.orders.application.usecase.query;

import io.github.corobo.shop.orders.application.port.in.query.FindExpiredOrdersQuery;
import io.github.corobo.shop.orders.application.port.out.query.OrderViews;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.UUID;

/**
 * Finds the expired orders through the read port.
 */
public class FindExpiredOrdersService implements FindExpiredOrdersQuery {

    private final OrderViews views;
    private final Clock clock;
    private final Duration paymentWindow;

    public FindExpiredOrdersService(OrderViews views, Clock clock, Duration paymentWindow) {
        this.views = views;
        this.clock = clock;
        this.paymentWindow = paymentWindow;
    }

    @Override
    public List<UUID> find() {
        return views.findPendingPlacedUpTo(clock.instant().minus(paymentWindow));
    }
}
