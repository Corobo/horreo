package io.github.corobo.shop.shipping.infrastructure.config;

import io.github.corobo.shop.shipping.application.port.in.command.PrepareShipmentUseCase;
import io.github.corobo.shop.shipping.application.port.in.projection.OrderSummaryProjection;
import io.github.corobo.shop.shipping.application.port.in.query.FindOrderSummaryQuery;
import io.github.corobo.shop.shipping.application.port.out.ShipmentRepository;
import io.github.corobo.shop.shipping.application.port.out.projection.OrderSummaryStore;
import io.github.corobo.shop.shipping.application.port.out.query.OrderSummaries;
import io.github.corobo.shop.shipping.application.usecase.command.PrepareShipmentService;
import io.github.corobo.shop.shipping.application.usecase.projection.OrderSummaryProjector;
import io.github.corobo.shop.shipping.application.usecase.query.FindOrderSummaryService;
import java.time.Clock;
import java.time.Duration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.PlatformTransactionManager;

/**
 * Registers the use cases as beans, typed as their inbound ports, with their transaction boundaries.
 */
@Configuration(proxyBeanMethods = false)
class UseCaseConfiguration {

    @Bean
    Clock clock() {
        return Clock.tick(Clock.systemUTC(), Duration.ofNanos(1_000));
    }

    @Bean
    PrepareShipmentUseCase prepareShipmentUseCase(ShipmentRepository shipments, Clock clock,
            PlatformTransactionManager transactions) {
        return UseCaseTransactions.readWrite(PrepareShipmentUseCase.class, new PrepareShipmentService(shipments, clock),
                transactions);
    }

    @Bean
    OrderSummaryProjection orderSummaryProjection(OrderSummaryStore store, PlatformTransactionManager transactions) {
        return UseCaseTransactions.readWrite(OrderSummaryProjection.class, new OrderSummaryProjector(store),
                transactions);
    }

    @Bean
    FindOrderSummaryQuery findOrderSummaryQuery(OrderSummaries summaries, PlatformTransactionManager transactions) {
        return UseCaseTransactions.readOnly(FindOrderSummaryQuery.class, new FindOrderSummaryService(summaries),
                transactions);
    }
}
