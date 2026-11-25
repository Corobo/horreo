package io.github.corobo.shop.shipping.infrastructure.config;

import io.github.corobo.shop.shipping.application.port.in.command.PrepareShipmentUseCase;
import io.github.corobo.shop.shipping.application.port.out.ShipmentRepository;
import io.github.corobo.shop.shipping.application.usecase.command.PrepareShipmentService;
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
    Clock clock() {
        return Clock.systemUTC();
    }

    @Bean
    PrepareShipmentUseCase prepareShipmentUseCase(ShipmentRepository shipments, Clock clock,
            PlatformTransactionManager transactions) {
        return UseCaseTransactions.readWrite(PrepareShipmentUseCase.class, new PrepareShipmentService(shipments, clock),
                transactions);
    }
}
