package io.github.corobo.shop.payments.infrastructure.config;

import io.github.corobo.shop.payments.application.port.in.GetPaymentUseCase;
import io.github.corobo.shop.payments.application.port.in.RequestPaymentUseCase;
import io.github.corobo.shop.payments.application.port.out.PaymentRepository;
import io.github.corobo.shop.payments.application.usecase.GetPaymentService;
import io.github.corobo.shop.payments.application.usecase.RequestPaymentService;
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
    RequestPaymentUseCase requestPaymentUseCase(PaymentRepository payments, Clock clock,
            PlatformTransactionManager transactions) {
        return UseCaseTransactions.readWrite(RequestPaymentUseCase.class,
                new RequestPaymentService(payments, clock), transactions);
    }

    @Bean
    GetPaymentUseCase getPaymentUseCase(PaymentRepository payments, PlatformTransactionManager transactions) {
        return UseCaseTransactions.readOnly(GetPaymentUseCase.class, new GetPaymentService(payments), transactions);
    }
}
