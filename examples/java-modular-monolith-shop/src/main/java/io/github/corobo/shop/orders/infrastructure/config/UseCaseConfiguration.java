package io.github.corobo.shop.orders.infrastructure.config;

import io.github.corobo.shop.orders.application.port.in.GetOrderUseCase;
import io.github.corobo.shop.orders.application.port.in.PlaceOrderUseCase;
import io.github.corobo.shop.orders.application.port.out.OrderEvents;
import io.github.corobo.shop.orders.application.port.out.OrderRepository;
import io.github.corobo.shop.orders.application.port.out.StockReservations;
import io.github.corobo.shop.orders.application.usecase.GetOrderService;
import io.github.corobo.shop.orders.application.usecase.PlaceOrderService;
import io.github.corobo.shop.shared.transaction.UseCaseTransactions;
import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.PlatformTransactionManager;

/**
 * Registers the use cases as beans, typed as their inbound ports, with their transaction boundaries.
 */
@Configuration(proxyBeanMethods = false)
class UseCaseConfiguration {

    @Bean
    PlaceOrderUseCase placeOrderUseCase(OrderRepository orders, StockReservations stock, OrderEvents events,
            Clock clock, PlatformTransactionManager transactions) {
        return UseCaseTransactions.readWrite(PlaceOrderUseCase.class,
                new PlaceOrderService(orders, stock, events, clock), transactions);
    }

    @Bean
    GetOrderUseCase getOrderUseCase(OrderRepository orders, PlatformTransactionManager transactions) {
        return UseCaseTransactions.readOnly(GetOrderUseCase.class, new GetOrderService(orders), transactions);
    }
}
