package io.github.corobo.shop.orders.infrastructure.config;

import io.github.corobo.shop.orders.application.port.in.command.CancelOrderUseCase;
import io.github.corobo.shop.orders.application.port.in.command.ExpireOrderUseCase;
import io.github.corobo.shop.orders.application.port.in.command.PlaceOrderUseCase;
import io.github.corobo.shop.orders.application.port.in.query.FindExpiredOrdersQuery;
import io.github.corobo.shop.orders.application.port.in.query.GetOrderQuery;
import io.github.corobo.shop.orders.application.port.out.OrderEventPublisher;
import io.github.corobo.shop.orders.application.port.out.OrderRepository;
import io.github.corobo.shop.orders.application.port.out.query.OrderViews;
import io.github.corobo.shop.orders.application.usecase.command.CancelOrderService;
import io.github.corobo.shop.orders.application.usecase.command.ExpireOrderService;
import io.github.corobo.shop.orders.application.usecase.command.PlaceOrderService;
import io.github.corobo.shop.orders.application.usecase.query.FindExpiredOrdersService;
import io.github.corobo.shop.orders.application.usecase.query.GetOrderService;
import java.time.Clock;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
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
    PlaceOrderUseCase placeOrderUseCase(OrderRepository orders, OrderEventPublisher events, Clock clock,
            PlatformTransactionManager transactions) {
        return UseCaseTransactions.readWrite(PlaceOrderUseCase.class, new PlaceOrderService(orders, events, clock),
                transactions);
    }

    @Bean
    CancelOrderUseCase cancelOrderUseCase(OrderRepository orders, OrderEventPublisher events, Clock clock,
            PlatformTransactionManager transactions) {
        return UseCaseTransactions.readWrite(CancelOrderUseCase.class, new CancelOrderService(orders, events, clock),
                transactions);
    }

    @Bean
    ExpireOrderUseCase expireOrderUseCase(OrderRepository orders, OrderEventPublisher events, Clock clock,
            @Value("${orders.payment-window:PT30M}") Duration paymentWindow, PlatformTransactionManager transactions) {
        return UseCaseTransactions.readWrite(ExpireOrderUseCase.class,
                new ExpireOrderService(orders, events, clock, paymentWindow), transactions);
    }

    @Bean
    FindExpiredOrdersQuery findExpiredOrdersQuery(OrderViews views, Clock clock,
            @Value("${orders.payment-window:PT30M}") Duration paymentWindow, PlatformTransactionManager transactions) {
        return UseCaseTransactions.readOnly(FindExpiredOrdersQuery.class,
                new FindExpiredOrdersService(views, clock, paymentWindow), transactions);
    }

    @Bean
    GetOrderQuery getOrderQuery(OrderViews views, PlatformTransactionManager transactions) {
        return UseCaseTransactions.readOnly(GetOrderQuery.class, new GetOrderService(views), transactions);
    }
}
