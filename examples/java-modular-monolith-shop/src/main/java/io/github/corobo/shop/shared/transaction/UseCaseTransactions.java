package io.github.corobo.shop.shared.transaction;

import org.springframework.aop.framework.ProxyFactory;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionManager;
import org.springframework.transaction.interceptor.DefaultTransactionAttribute;
import org.springframework.transaction.interceptor.MatchAlwaysTransactionAttributeSource;
import org.springframework.transaction.interceptor.TransactionInterceptor;

/**
 * Gives framework-free use cases their transaction boundary. Every call through the returned port runs in one
 * transaction, rolled back on any runtime exception.
 */
public final class UseCaseTransactions {

    private UseCaseTransactions() {
    }

    public static <T> T readWrite(Class<T> port, T useCase, PlatformTransactionManager transactions) {
        return proxy(port, useCase, transactions, false);
    }

    public static <T> T readOnly(Class<T> port, T useCase, PlatformTransactionManager transactions) {
        return proxy(port, useCase, transactions, true);
    }

    private static <T> T proxy(Class<T> port, T useCase, PlatformTransactionManager transactions, boolean readOnly) {
        var attribute = new DefaultTransactionAttribute();
        attribute.setReadOnly(readOnly);
        var source = new MatchAlwaysTransactionAttributeSource();
        source.setTransactionAttribute(attribute);
        var factory = new ProxyFactory(useCase);
        factory.setInterfaces(port);
        // Typed as TransactionManager: the constructor taking a PlatformTransactionManager is deprecated.
        factory.addAdvice(new TransactionInterceptor((TransactionManager) transactions, source));
        return port.cast(factory.getProxy());
    }
}
