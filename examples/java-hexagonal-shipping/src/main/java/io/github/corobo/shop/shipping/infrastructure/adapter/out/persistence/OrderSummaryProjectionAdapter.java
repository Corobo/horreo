package io.github.corobo.shop.shipping.infrastructure.adapter.out.persistence;

import io.github.corobo.shop.shipping.application.port.in.query.OrderSummaryView;
import io.github.corobo.shop.shipping.application.port.out.projection.OrderSummaryChange;
import io.github.corobo.shop.shipping.application.port.out.projection.OrderSummaryStore;
import io.github.corobo.shop.shipping.application.port.out.query.OrderSummaries;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * Writes and reads the order summary table. Each change is one upsert that never moves the status backwards.
 */
@Component
class OrderSummaryProjectionAdapter implements OrderSummaryStore, OrderSummaries {

    private final JdbcClient jdbc;

    OrderSummaryProjectionAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void apply(OrderSummaryChange change) {
        jdbc.sql("""
                insert into order_summary (order_id, customer_id, total_cents, placed_at, status, last_event_at)
                values (:orderId, :customerId, :totalCents, :placedAt, :status, :eventTime)
                on conflict (order_id) do update set
                    customer_id   = coalesce(order_summary.customer_id, excluded.customer_id),
                    total_cents   = coalesce(order_summary.total_cents, excluded.total_cents),
                    placed_at     = coalesce(order_summary.placed_at, excluded.placed_at),
                    status        = case when excluded.last_event_at > order_summary.last_event_at
                                         then excluded.status else order_summary.status end,
                    last_event_at = greatest(order_summary.last_event_at, excluded.last_event_at)
                """)
                .param("orderId", change.orderId())
                .param("customerId", change.customerId())
                .param("totalCents", change.totalCents())
                .param("placedAt", timestamp(change.placedAt()))
                .param("status", change.status())
                .param("eventTime", timestamp(change.eventTime()))
                .update();
    }

    @Override
    public Optional<OrderSummaryView> findById(UUID orderId) {
        return jdbc.sql("""
                select order_id, customer_id, total_cents, placed_at, status from order_summary
                where order_id = :orderId
                """)
                .param("orderId", orderId)
                .query((rs, row) -> new OrderSummaryView(rs.getObject("order_id", UUID.class),
                        rs.getObject("customer_id", UUID.class), rs.getObject("total_cents", Long.class),
                        instant(rs.getTimestamp("placed_at")), rs.getString("status")))
                .optional();
    }

    private static Timestamp timestamp(Instant instant) {
        return instant == null ? null : Timestamp.from(instant);
    }

    private static Instant instant(Timestamp timestamp) {
        return timestamp == null ? null : timestamp.toInstant();
    }
}
