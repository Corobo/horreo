package io.github.corobo.shop.billing.framework.config;

import io.github.corobo.shop.billing.usecase.boundary.in.IssueInvoiceUseCase;
import io.github.corobo.shop.billing.usecase.boundary.in.PayInvoiceUseCase;
import io.github.corobo.shop.billing.usecase.boundary.out.InvoiceRepository;
import io.github.corobo.shop.billing.usecase.interactor.IssueInvoiceService;
import io.github.corobo.shop.billing.usecase.interactor.PayInvoiceService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.PlatformTransactionManager;

/**
 * Registers the use cases as beans, typed as their inbound ports, with their transaction boundaries.
 */
@Configuration(proxyBeanMethods = false)
class UseCaseConfiguration {

    @Bean
    IssueInvoiceUseCase issueInvoiceUseCase(InvoiceRepository invoices, PlatformTransactionManager transactions) {
        return UseCaseTransactions.readWrite(IssueInvoiceUseCase.class, new IssueInvoiceService(invoices), transactions);
    }

    @Bean
    PayInvoiceUseCase payInvoiceUseCase(InvoiceRepository invoices, PlatformTransactionManager transactions) {
        return UseCaseTransactions.readWrite(PayInvoiceUseCase.class, new PayInvoiceService(invoices), transactions);
    }
}
