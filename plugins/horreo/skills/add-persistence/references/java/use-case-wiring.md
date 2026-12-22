<!-- synced from shared/references/java/use-case-wiring.md; do not edit -->
# Wiring use cases in a hexagonal Java project

In the `hexagonal` base, use cases are plain classes: no stereotype and
no transaction annotations. They are registered as beans, and given
their transaction boundary, from the configuration package (see the
project's ADR on wiring, or horreo's ADR 0005). This file is the single
description of how; `<configuration package>` is the role of that name
in [layouts.md](layouts.md).

## `UseCaseConfiguration`

Use cases are declared in a configuration class in the configuration
package, each bean **typed as its inbound port**. If the class exists,
add to it; otherwise create it:

```java
package <configuration package>;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.PlatformTransactionManager;

/**
 * Registers the use cases as beans, typed as their inbound ports, with their transaction boundaries.
 */
@Configuration(proxyBeanMethods = false)
class UseCaseConfiguration {

    @Bean
    PlaceOrderUseCase placeOrderUseCase(OrderRepository orders, PlatformTransactionManager transactions) {
        return UseCaseTransactions.readWrite(PlaceOrderUseCase.class, new PlaceOrderService(orders), transactions);
    }

    @Bean
    GetOrderUseCase getOrderUseCase(OrderRepository orders, PlatformTransactionManager transactions) {
        return UseCaseTransactions.readOnly(GetOrderUseCase.class, new GetOrderService(orders), transactions);
    }
}
```

- The bean method is named after the port, with a lowercase initial.
- With the `cqrs` add-on the port of a query is named `<Name>Query` and
  its class takes the read port, not the repository:

  ```java
  @Bean
  GetOrderQuery getOrderQuery(OrderViews views, PlatformTransactionManager transactions) {
      return UseCaseTransactions.readOnly(GetOrderQuery.class, new GetOrderService(views), transactions);
  }
  ```
- A use case that changes state uses `readWrite`; one that only reads
  uses `readOnly` (with the `cqrs` add-on: everything under the command
  and query sub-packages respectively).
- Constructor arguments that are not ports are provided by the same
  class: a `java.time.Clock` bean, if a use case takes one and no such
  bean exists, and settings such as a `Duration` bound with
  `@Value("${<project prefix>.<setting>:<default>}")`, with the default
  also written in `application.yaml`. The clock is
  `Clock.tick(Clock.systemUTC(), Duration.ofNanos(1_000))`: on Linux the
  system clock gives nanoseconds and PostgreSQL keeps microseconds, so a
  time would change between the object just created and the one read
  back.

**Register a use case only when every port it takes has an adapter.** A
bean whose port has no implementation stops the application from
starting. A use case that works on an aggregate nothing stores yet stays
a plain class, covered by its test with fakes, until `add-persistence`
gives its repository port an adapter and registers it.

**Without the `persistence` add-on** there is no transaction manager and
no `UseCaseTransactions`. A use case whose ports are all implemented
(for example by a client of another service) is returned as it is:

```java
@Bean
ConvertPriceUseCase convertPriceUseCase(ExchangeRates rates) {
    return new ConvertPriceService(rates);
}
```

When `persistence` is added later, it wraps these beans, except the ones
below.

**A use case that calls another service over HTTP is never wrapped**, with
or without `persistence`: the transaction would hold a connection while
that service answers. What it stores goes through the inbound port of a
second use case, which is wrapped.

If use cases are already registered some other way (for example with
`@Service` in the application ring, which breaks the base's rules), stop
and tell the user instead of mixing both styles.

## `UseCaseTransactions`

Needed as soon as one use case runs against a database. Create it once,
in the configuration package, if it does not exist:

```java
package <configuration package>;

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
final class UseCaseTransactions {

    private UseCaseTransactions() {
    }

    static <T> T readWrite(Class<T> port, T useCase, PlatformTransactionManager transactions) {
        return proxy(port, useCase, transactions, false);
    }

    static <T> T readOnly(Class<T> port, T useCase, PlatformTransactionManager transactions) {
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
```

## In a `modular-monolith`

- `UseCaseTransactions` exists **once for the project**, in
  `<base package>.shared.transaction`, as a `public` class with `public`
  methods. Never copy it into a module. If it does not exist, create it
  there from the listing above, with that package and `public` on the
  class and on `readWrite` and `readOnly`.
- Each hexagonal module has its own `UseCaseConfiguration` in its
  configuration package, importing that class.
- Beans that are not specific to a module, such as the `Clock`, are
  declared once in a configuration class in `<base package>.shared.config`
  and not again in a module.
- `@Bean` method names are global: two modules cannot both declare
  `getOrderUseCase`. The port name normally makes them unique; if it
  does not, prefix the method with the module name.
