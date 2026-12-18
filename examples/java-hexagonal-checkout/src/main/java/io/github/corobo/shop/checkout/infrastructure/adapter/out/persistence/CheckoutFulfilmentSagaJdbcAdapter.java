package io.github.corobo.shop.checkout.infrastructure.adapter.out.persistence;

import io.github.corobo.shop.checkout.application.port.out.CheckoutFulfilmentSagaRepository;
import io.github.corobo.shop.checkout.domain.CheckoutFulfilmentSaga;
import io.github.corobo.shop.checkout.domain.CheckoutId;
import io.github.corobo.shop.checkout.domain.FulfilmentStep;
import io.github.corobo.shop.checkout.domain.Money;
import java.sql.Timestamp;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * Stores the state of each fulfilment in one row, with a version: saving a fulfilment whose row changed since it was
 * loaded fails, so two replies handled at the same time cannot both move it on.
 */
@Component
class CheckoutFulfilmentSagaJdbcAdapter implements CheckoutFulfilmentSagaRepository {

    private final JdbcClient jdbc;

    CheckoutFulfilmentSagaJdbcAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void save(CheckoutFulfilmentSaga fulfilment) {
        if (fulfilment.version() == 0) {
            jdbc.sql("""
                    insert into checkout_fulfilment_saga
                        (checkout_id, customer_id, amount_minor, currency, step, version, started_at, updated_at)
                    values (:checkoutId, :customerId, :amountMinor, :currency, :step, 1, :startedAt, :updatedAt)
                    """)
                    .param("checkoutId", fulfilment.checkoutId().value())
                    .param("customerId", fulfilment.customerId())
                    .param("amountMinor", fulfilment.amount().amountMinor())
                    .param("currency", fulfilment.amount().currency())
                    .param("step", fulfilment.step().name())
                    .param("startedAt", Timestamp.from(fulfilment.startedAt()))
                    .param("updatedAt", Timestamp.from(fulfilment.updatedAt()))
                    .update();
            return;
        }
        var updated = jdbc.sql("""
                update checkout_fulfilment_saga set step = :step, updated_at = :updatedAt, version = version + 1
                where checkout_id = :checkoutId and version = :version
                """)
                .param("step", fulfilment.step().name())
                .param("updatedAt", Timestamp.from(fulfilment.updatedAt()))
                .param("checkoutId", fulfilment.checkoutId().value())
                .param("version", fulfilment.version())
                .update();
        if (updated == 0) {
            throw new OptimisticLockingFailureException(
                    "Fulfilment of checkout %s changed after version %d".formatted(fulfilment.checkoutId().value(),
                            fulfilment.version()));
        }
    }

    @Override
    public Optional<CheckoutFulfilmentSaga> findByCheckoutId(CheckoutId checkoutId) {
        return jdbc.sql("""
                select checkout_id, customer_id, amount_minor, currency, step, version, started_at, updated_at
                from checkout_fulfilment_saga where checkout_id = :checkoutId
                """)
                .param("checkoutId", checkoutId.value())
                .query((row, number) -> CheckoutFulfilmentSaga.restore(
                        new CheckoutId(row.getObject("checkout_id", UUID.class)),
                        row.getObject("customer_id", UUID.class),
                        new Money(row.getLong("amount_minor"), row.getString("currency")),
                        row.getTimestamp("started_at").toInstant(), FulfilmentStep.valueOf(row.getString("step")),
                        row.getTimestamp("updated_at").toInstant(), row.getLong("version")))
                .optional();
    }
}
