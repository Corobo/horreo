package io.github.corobo.shop.checkout.infrastructure.config;

import io.github.corobo.shop.checkout.application.port.in.command.CancelCheckoutUseCase;
import io.github.corobo.shop.checkout.application.port.in.command.HandlePaymentReplyUseCase;
import io.github.corobo.shop.checkout.application.port.in.command.HandleStockReplyUseCase;
import io.github.corobo.shop.checkout.application.port.in.command.PlaceCheckoutUseCase;
import io.github.corobo.shop.checkout.application.port.in.command.StartCheckoutFulfilmentUseCase;
import io.github.corobo.shop.checkout.application.port.out.CheckoutEventPublisher;
import io.github.corobo.shop.checkout.application.port.out.CheckoutFulfilmentSagaRepository;
import io.github.corobo.shop.checkout.application.port.out.CheckoutRepository;
import io.github.corobo.shop.checkout.application.port.out.FulfilmentCommandSender;
import io.github.corobo.shop.checkout.application.usecase.command.CancelCheckoutService;
import io.github.corobo.shop.checkout.application.usecase.command.HandlePaymentReplyService;
import io.github.corobo.shop.checkout.application.usecase.command.HandleStockReplyService;
import io.github.corobo.shop.checkout.application.usecase.command.PlaceCheckoutService;
import io.github.corobo.shop.checkout.application.usecase.command.StartCheckoutFulfilmentService;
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
    PlaceCheckoutUseCase placeCheckoutUseCase(CheckoutRepository checkouts, CheckoutEventPublisher events, Clock clock,
            PlatformTransactionManager transactions) {
        return UseCaseTransactions.readWrite(PlaceCheckoutUseCase.class, new PlaceCheckoutService(checkouts, events, clock),
                transactions);
    }

    @Bean
    CancelCheckoutUseCase cancelCheckoutUseCase(CheckoutRepository checkouts, CheckoutEventPublisher events, Clock clock,
            PlatformTransactionManager transactions) {
        return UseCaseTransactions.readWrite(CancelCheckoutUseCase.class,
                new CancelCheckoutService(checkouts, events, clock), transactions);
    }

    @Bean
    StartCheckoutFulfilmentUseCase startCheckoutFulfilmentUseCase(CheckoutRepository checkouts,
            CheckoutFulfilmentSagaRepository fulfilments, FulfilmentCommandSender commands, Clock clock,
            PlatformTransactionManager transactions) {
        return UseCaseTransactions.readWrite(StartCheckoutFulfilmentUseCase.class,
                new StartCheckoutFulfilmentService(checkouts, fulfilments, commands, clock), transactions);
    }

    @Bean
    HandleStockReplyUseCase handleStockReplyUseCase(CheckoutFulfilmentSagaRepository fulfilments,
            FulfilmentCommandSender commands, CheckoutRepository checkouts, CheckoutEventPublisher events, Clock clock,
            PlatformTransactionManager transactions) {
        return UseCaseTransactions.readWrite(HandleStockReplyUseCase.class,
                new HandleStockReplyService(fulfilments, commands, checkouts, events, clock), transactions);
    }

    @Bean
    HandlePaymentReplyUseCase handlePaymentReplyUseCase(CheckoutFulfilmentSagaRepository fulfilments,
            FulfilmentCommandSender commands, CheckoutRepository checkouts, CheckoutEventPublisher events, Clock clock,
            PlatformTransactionManager transactions) {
        return UseCaseTransactions.readWrite(HandlePaymentReplyUseCase.class,
                new HandlePaymentReplyService(fulfilments, commands, checkouts, events, clock), transactions);
    }
}
