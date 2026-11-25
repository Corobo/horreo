# Persistence for Java projects

PostgreSQL through Spring Data JPA, schema managed by Flyway, integration
tests against PostgreSQL in a container. Versions come from
[java/versions.md](java/versions.md): declare Spring Boot managed
dependencies without a version. Migration rules are in
[java/migrations.md](java/migrations.md); package layouts in
[java/layouts.md](java/layouts.md).

`<base package>` is `project.base-package` from the manifest and
`<base package path>` the same with `/` instead of `.`.

## Before you start

Run the build and make sure it passes:

```bash
./mvnw -B verify
```

## 1. Dependencies

Add to the `<dependencies>` of `pom.xml`:

```xml
<dependency>
  <groupId>org.springframework.boot</groupId>
  <artifactId>spring-boot-starter-data-jpa</artifactId>
</dependency>
<dependency>
  <groupId>org.springframework.boot</groupId>
  <artifactId>spring-boot-starter-flyway</artifactId>
</dependency>
<dependency>
  <groupId>org.flywaydb</groupId>
  <artifactId>flyway-database-postgresql</artifactId>
</dependency>
<dependency>
  <groupId>org.postgresql</groupId>
  <artifactId>postgresql</artifactId>
  <scope>runtime</scope>
</dependency>
```

And for the tests:

```xml
<dependency>
  <groupId>org.springframework.boot</groupId>
  <artifactId>spring-boot-starter-data-jpa-test</artifactId>
  <scope>test</scope>
</dependency>
<dependency>
  <groupId>org.springframework.boot</groupId>
  <artifactId>spring-boot-testcontainers</artifactId>
  <scope>test</scope>
</dependency>
<dependency>
  <groupId>org.testcontainers</groupId>
  <artifactId>testcontainers-postgresql</artifactId>
  <scope>test</scope>
</dependency>
```

## 2. Build setting

The Flyway parent POM declares two extra Maven repositories that refuse
anonymous requests, and Maven warns about them on every build. Create
`.mvn/maven.config` with this single line, or append it if the file
exists:

```text
-Daether.remoteRepositoryFilter.prefixes.resolvePrefixFiles=false
```

It only stops Maven from asking repositories for their prefix index; the
build resolves the same artifacts.

## 3. Configuration

Add to `src/main/resources/application.yaml`, merging with what is there:

```yaml
spring:
  jpa:
    open-in-view: false
    hibernate:
      ddl-auto: validate
```

`validate` makes the application refuse to start when a mapping does not
match the migrations. The connection settings (`spring.datasource.*`) are
not written here: in tests they come from the container, and in each
environment from its own configuration.

Create the folder `src/main/resources/db/migration/`. If there is
nothing to persist yet, it stays empty and git does not keep it. The
build still passes; Flyway logs "No migrations found" at startup until the
first migration is added. Say so in the summary.

## 4. Test database

Create `src/test/java/<base package path>/TestcontainersConfiguration.java`:

```java
package <base package>;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * Containers for the integration tests. Spring Boot connects to them through {@code @ServiceConnection}.
 */
@TestConfiguration(proxyBeanMethods = false)
public class TestcontainersConfiguration {

    @Bean
    @ServiceConnection
    PostgreSQLContainer postgres() {
        return new PostgreSQLContainer("postgres:18.7-alpine");
    }
}
```

Take the image tag from the container images table in
[java/versions.md](java/versions.md). Other add-ons add their containers to
this same class.

Create `src/test/java/<base package path>/TestApplication.java`, which
runs the application locally against the same containers
(`./mvnw spring-boot:test-run`):

```java
package <base package>;

import org.springframework.boot.SpringApplication;

public class TestApplication {

    public static void main(String[] args) {
        SpringApplication.from(Application::main).with(TestcontainersConfiguration.class).run(args);
    }
}
```

The application context now needs a database. Add
`@Import(TestcontainersConfiguration.class)` to the existing
`ApplicationTests` (show the diff first):

```java
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class ApplicationTests {
```

with `import org.springframework.context.annotation.Import;`.

## 5. Base `layered`

Model classes in `model` are the JPA entities. Repositories in
`repository` are Spring Data interfaces. Services own the transactions.

For each model class to persist:

1. **Mapping.** Annotate the class with `@Entity` and `@Table`, the id
   with `@Id`, and add a `protected` no-argument constructor for JPA. Keep
   the existing constructors and methods: invariants stay in the model.
   Value types become `@Embeddable` classes or `@Embedded` fields.

   ```java
   @Entity
   @Table(name = "product")
   public class Product {

       @Id
       private UUID id;

       private String name;

       protected Product() {
           // for JPA
       }
       …
   }
   ```

2. **Repository** in `repository`:

   ```java
   public interface ProductRepository extends JpaRepository<Product, UUID> {
   }
   ```

3. **Migration** creating the table, following
   [java/migrations.md](java/migrations.md).

4. **Transactions.** Service methods that write are annotated with
   `@Transactional`; methods that only read with
   `@Transactional(readOnly = true)`
   (`org.springframework.transaction.annotation.Transactional`). If there
   are no services yet, say that whoever writes them must follow this
   rule.

5. **Integration test** in `src/test/java/<base package path>/repository/`:

   ```java
   @DataJpaTest
   @Import(TestcontainersConfiguration.class)
   class ProductRepositoryTest {

       @Autowired
       ProductRepository products;

       @Test
       void storesAndLoadsAProduct() {
           var product = new Product(UUID.randomUUID(), "Mug", 1200);
           products.saveAndFlush(product);

           assertThat(products.findById(product.getId())).get()
                   .extracting(Product::getName).isEqualTo("Mug");
       }
   }
   ```

   `@DataJpaTest` is
   `org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest`.
   Each test runs in a transaction that is rolled back.

### Architecture rules for `layered`

Append to `ArchitectureTest`, reusing its package constants, and add a
constant `CONFIG` for `<base package>.config..` if it does not exist:

```java
@ArchTest
static final ArchRule jpa_is_only_used_by_the_model_and_the_repositories =
        noClasses().that().resideOutsideOfPackages(MODEL, REPOSITORY, CONFIG)
                .should().dependOnClassesThat().resideInAPackage("jakarta.persistence..")
                .allowEmptyShould(true);

@ArchTest
static final ArchRule spring_data_is_only_used_by_the_repositories =
        noClasses().that().resideOutsideOfPackages(REPOSITORY, CONFIG)
                .should().dependOnClassesThat().resideInAPackage("org.springframework.data..")
                .allowEmptyShould(true);
```

## 6. Base `hexagonal`

Package names depend on the manifest's `naming`; use the table in
[java/layouts.md](java/layouts.md). Below, *outbound adapters*, *domain*
and so on are the roles in that table.

The domain stays free of JPA. Mapping classes live in a `persistence`
sub-package of the outbound adapters and are package-private.

For each aggregate to persist there must be an outbound port in the
outbound ports package, such as `OrderRepository` with `save` and
`findById`. If the use cases do not define one yet, propose it, show it
and write it after confirmation; it is a plain interface in domain types.

The domain needs a way to rebuild an aggregate from stored state without
running the creation rules again (and without publishing creation
events). If the aggregate has none, add a static factory such as
`Order.restore(…)` after showing it to the user. That is a domain method,
written with JDK types only.

For each aggregate, in `<outbound adapters>.persistence`:

1. **JPA entity** mirroring the stored state, named `<Aggregate>Entity`,
   with `@Entity`, `@Table`, `@Id`, getters and setters, a public
   no-argument constructor, and `@ElementCollection` or `@OneToMany` for
   the parts of the aggregate. Child value objects become `@Embeddable`
   classes in the same package.
2. **Spring Data repository**, package-private:

   ```java
   interface OrderJpaRepository extends JpaRepository<OrderEntity, UUID> {
   }
   ```

3. **Adapter** implementing the port. It maps both ways and never returns
   an entity:

   ```java
   @Component
   class OrderPersistenceAdapter implements OrderRepository {

       private final OrderJpaRepository orders;

       OrderPersistenceAdapter(OrderJpaRepository orders) {
           this.orders = orders;
       }

       @Override
       public void save(Order order) {
           var entity = orders.findById(order.id().value()).orElseGet(OrderEntity::new);
           // copy every field of the aggregate onto the entity
           orders.save(entity);
       }

       @Override
       public Optional<Order> findById(OrderId id) {
           return orders.findById(id.value()).map(OrderPersistenceAdapter::toDomain);
       }
       …
   }
   ```

   Loading the existing entity before copying keeps updates and inserts
   on the same path. The `@Component` annotation is allowed: adapters are
   infrastructure.

4. **Migration** creating the tables, following
   [java/migrations.md](java/migrations.md).

5. **Integration test** in the matching test package:

   ```java
   @DataJpaTest
   @Import({TestcontainersConfiguration.class, OrderPersistenceAdapter.class})
   class OrderPersistenceAdapterTest {

       @Autowired
       OrderRepository orders;

       @Test
       void storesAndRestoresAnOrder() { … }
   }
   ```

   It works through the port interface and compares the restored
   aggregate with the saved one, for example with AssertJ's
   `usingRecursiveComparison()`, ignoring the field that holds pending
   domain events if the aggregate has one. Truncate instants to
   microseconds in the test data: that is PostgreSQL's precision.

**Read ports.** With the `cqrs` add-on, the outbound ports package has a
`query` sub-package of read ports that return views. Implement each one
in the same `persistence` package, in its own adapter (for example
`OrderViewsAdapter implements OrderViews`), reading the entities or a
query result and mapping them straight to the view, without building the
aggregate. Cover it in the same integration test.

### Transactions in `hexagonal`

If there are no use cases yet, skip this part: the first use case
generated later creates `UseCaseTransactions` and its configuration.

Use cases carry no annotations; their transaction boundary is applied in
the configuration package (see the project's ADR on wiring, or horreo's
ADR 0005). Create `UseCaseTransactions` in the configuration package:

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

Use cases are declared as beans in a configuration class in the same
package, typed as their inbound port. If such a class exists, wrap the
existing bean methods; otherwise create `UseCaseConfiguration`:

```java
@Configuration(proxyBeanMethods = false)
class UseCaseConfiguration {

    @Bean
    PlaceOrderUseCase placeOrderUseCase(OrderRepository orders, PlatformTransactionManager transactions) {
        return UseCaseTransactions.readWrite(PlaceOrderUseCase.class, new PlaceOrderService(orders), transactions);
    }

    @Bean
    GetOrderQuery getOrderQuery(OrderRepository orders, PlatformTransactionManager transactions) {
        return UseCaseTransactions.readOnly(GetOrderQuery.class, new GetOrderService(orders), transactions);
    }
}
```

Commands use `readWrite`; queries use `readOnly` (with the `cqrs`
add-on, everything under the command and query sub-packages
respectively).

Constructor arguments of a use case that are not ports are provided by
the same class: a `java.time.Clock` bean (`Clock.systemUTC()`) if a use
case takes one, and settings such as a `Duration` bound with
`@Value("${<project prefix>.<setting>:<default>}")`, with the default
also written in `application.yaml`.

If use cases are
already registered some other way (for example with `@Service` in the
application ring, which breaks the base's rules), stop and tell the user
instead of mixing both styles.

### Architecture rules for `hexagonal`

Append to `ArchitectureTest`, reusing its constants. Add constants for the
persistence adapter and the configuration package if they are missing,
for example
`PERSISTENCE_ADAPTER = "<outbound adapters>.persistence.."` and
`CONFIG = "<configuration package>.."`:

```java
@ArchTest
static final ArchRule jpa_is_only_used_by_the_persistence_adapter =
        noClasses().that().resideOutsideOfPackages(PERSISTENCE_ADAPTER, CONFIG)
                .should().dependOnClassesThat().resideInAnyPackage("jakarta.persistence..", "org.springframework.data..")
                .allowEmptyShould(true);
```

## 7. Build

```bash
./mvnw -B verify
```

Expected: the build passes with no warnings, Flyway applies every
migration in the container database, and the repository or adapter tests,
`ApplicationTests` and `ArchitectureTest` pass.

If Testcontainers reports that it cannot find a Docker environment, the
problem is the machine, not the project: tell the user that a container
runtime is needed for the integration tests.

## Without Python

Only the manifest steps use Python; follow
[manifest.md](manifest.md) to validate and record the add-on by hand.
