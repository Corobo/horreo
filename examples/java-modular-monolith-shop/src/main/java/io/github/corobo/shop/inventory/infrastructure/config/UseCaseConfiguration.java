package io.github.corobo.shop.inventory.infrastructure.config;

import io.github.corobo.shop.inventory.application.port.in.CountStockUseCase;
import io.github.corobo.shop.inventory.application.port.in.GetStockUseCase;
import io.github.corobo.shop.inventory.application.port.in.ReserveStockUseCase;
import io.github.corobo.shop.inventory.application.port.out.StockRepository;
import io.github.corobo.shop.inventory.application.usecase.CountStockService;
import io.github.corobo.shop.inventory.application.usecase.GetStockService;
import io.github.corobo.shop.inventory.application.usecase.ReserveStockService;
import io.github.corobo.shop.shared.transaction.UseCaseTransactions;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.PlatformTransactionManager;

/**
 * Registers the use cases as beans, typed as their inbound ports, with their transaction boundaries.
 */
@Configuration(proxyBeanMethods = false)
class UseCaseConfiguration {

    @Bean
    CountStockUseCase countStockUseCase(StockRepository stock, PlatformTransactionManager transactions) {
        return UseCaseTransactions.readWrite(CountStockUseCase.class, new CountStockService(stock), transactions);
    }

    @Bean
    ReserveStockUseCase reserveStockUseCase(StockRepository stock, PlatformTransactionManager transactions) {
        return UseCaseTransactions.readWrite(ReserveStockUseCase.class, new ReserveStockService(stock), transactions);
    }

    @Bean
    GetStockUseCase getStockUseCase(StockRepository stock, PlatformTransactionManager transactions) {
        return UseCaseTransactions.readOnly(GetStockUseCase.class, new GetStockService(stock), transactions);
    }
}
