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
exists. A project without its own `.mvn/` folder uses the one above it:
the line goes there (*Inside a larger repository* in
[java/versions.md](java/versions.md)):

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

**Personal data in the log.** When a row breaks a constraint, PostgreSQL
puts its values in the error (`Detail: Failing row contains (…)` for a
`check`, `Detail: Key (…)=(…) already exists.` for a `unique`), and
Hibernate writes that error in the log of the application. The listing
leaves it so, because the detail helps to find the cause. In a project
that stores personal data, set by hand the property of the driver that
leaves it out, `spring.datasource.hikari.data-source-properties.logServerErrorDetail: false`,
in the same file. With it, a rejected `check` and a rejected `unique` left
no value of the row in the log of the application, stack trace included,
and the name of the constraint was still there. PostgreSQL still wrote both
rows in its own log, which this property does not change.

Create the folder `src/main/resources/db/migration/`. If there is
nothing to persist yet, it stays empty and git does not keep it. The
build still passes; Flyway logs "No migrations found" at startup until the
first migration is added. Say so in the summary.

## 4. Test database

Create `src/test/java/<base package path>/DatabaseConfiguration.java`:

```java
package <base package>;

import java.sql.SQLException;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.boot.jdbc.autoconfigure.JdbcConnectionDetails;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * The database of the integration tests: one PostgreSQL for the whole build and, in it, a database of its own for
 * each application context.
 */
@TestConfiguration(proxyBeanMethods = false)
public class DatabaseConfiguration {

    /**
     * Not a bean, or Spring Boot would stop it with the first context that closes. It takes 400 connections because
     * each context keeps its pool open.
     */
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18.7-alpine")
            .withCommand("postgres", "-c", "fsync=off", "-c", "max_connections=400");

    private static final AtomicInteger DATABASES = new AtomicInteger();

    @Bean
    JdbcConnectionDetails postgres() throws SQLException {
        POSTGRES.start();
        var database = "test_" + DATABASES.incrementAndGet();
        try (var connection = POSTGRES.createConnection(""); var statement = connection.createStatement()) {
            statement.execute("create database " + database);
        }
        return new JdbcConnectionDetails() {

            @Override
            public String getJdbcUrl() {
                return "jdbc:postgresql://" + POSTGRES.getHost() + ":" + POSTGRES.getMappedPort(5432) + "/" + database;
            }

            @Override
            public String getUsername() {
                return POSTGRES.getUsername();
            }

            @Override
            public String getPassword() {
                return POSTGRES.getPassword();
            }
        };
    }
}
```

The tag of the listing is the default one. Use the project's if it has
another: *A project's own versions* in
[java/versions.md](java/versions.md).

Create `src/test/java/<base package path>/TestcontainersConfiguration.java`:

```java
package <base package>;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Import;

/**
 * What the tests that start the whole application need: the database and the containers of other add-ons.
 */
@TestConfiguration(proxyBeanMethods = false)
@Import(DatabaseConfiguration.class)
public class TestcontainersConfiguration {
}
```

Other add-ons add their containers, such as a broker, to this second
class. A `@DataJpaTest` imports `DatabaseConfiguration`, so it does not
start them; a `@SpringBootTest` and `TestApplication` import
`TestcontainersConfiguration`.

Create `src/test/resources/config/application.yaml`, or add this to it
if it exists (`add-scheduled-jobs` uses the same file):

```yaml
spring:
  test:
    database:
      replace: none # each @DataJpaTest uses the database of DatabaseConfiguration
```

Without it every `@DataJpaTest` fails with "Failed to replace DataSource
with an embedded database". The folder matters: a
`src/test/resources/application.yaml` would replace the main one.

The contexts do not share one database, because some tests commit: a test
of another context that asserts a whole table would find their rows. Nor
do they share a broker: the listeners of a context that is not in use
could take the events of a test. Spring pauses such a context, but with
Kafka `add-messaging-consumer` turns that pause off.

Built from this section in a new `layered` project without a broker, and
with one broker or the other added to it afterwards. The examples of the
repository were moved to it: `layered` and `hexagonal` without a broker,
`hexagonal` with Kafka and with RabbitMQ, `vertical-slice` with Kafka, and
a `modular-monolith` of hexagonal modules with the Keycloak of `add-auth`.
Each build started one PostgreSQL. **Not built yet:** more than 21
contexts with a database in one build, several test JVMs at once
(`forkCount`), and Testcontainers without Ryuk, the container that removes
PostgreSQL when the build ends.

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

**A project from before `DatabaseConfiguration`** keeps working as it
is, and nothing here is changed in it unless the user asks: its
`TestcontainersConfiguration` declares PostgreSQL as a bean, and every
context that imports it, a `@DataJpaTest` too, starts one, and a broker if
there is one. To move it, when its tests run out of memory for example:

1. Create `DatabaseConfiguration`, with the project's tag, and add the
   property of `src/test/resources/config/application.yaml`.
2. In `TestcontainersConfiguration`, remove the bean of PostgreSQL and
   add `@Import(DatabaseConfiguration.class)`. The other beans stay.
3. In each `@DataJpaTest`, import `DatabaseConfiguration` instead of
   `TestcontainersConfiguration`. The `@SpringBootTest` do not change.
4. A test or a helper that takes the `PostgreSQLContainer` (the
   `ScratchSchema` of `generate-migration`) takes a
   `JdbcConnectionDetails` instead: it has the same `getJdbcUrl()`,
   `getUsername()` and `getPassword()`.

A project that still runs out of memory can put
`spring.test.context.cache.maxSize=4` in
`src/test/resources/spring.properties`, next to what the file already
has: fewer contexts stay open, and the build takes longer. The move was built on the seven examples of the
repository and on a `vertical-slice` project with Kafka and a
`ScratchSchema`, each with the same tests before and after.

`./mvnw spring-boot:run` no longer starts without a database. If the
project's `README.md` has the `Run` section that `scaffold-project`
writes, replace its command with `./mvnw spring-boot:test-run` and say,
there and under `Build and test`, that a container runtime such as
Docker is needed (show the diff first). A project without a wrapper of
its own gets the path to the nearest one above it instead of
`./mvnw` in every command written to its README, as *The
wrapper* in [java/versions.md](java/versions.md) says (for example
`../../mvnw spring-boot:test-run`).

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
   @Import(DatabaseConfiguration.class)
   class ProductRepositoryTest {

       @Autowired
       ProductRepository products;

       @Autowired
       TestEntityManager entityManager;

       @Test
       void storesAndLoadsAProduct() {
           var product = new Product(UUID.randomUUID(), "Mug", 1200);
           products.saveAndFlush(product);
           entityManager.clear();

           assertThat(products.findById(product.getId())).get()
                   .extracting(Product::getName).isEqualTo("Mug");
       }
   }
   ```

   `@DataJpaTest` is
   `org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest` and
   `TestEntityManager` is
   `org.springframework.boot.jpa.test.autoconfigure.TestEntityManager`.
   Each test runs in a transaction that is rolled back. Inside it,
   `findById` right after a save returns the object just saved without
   reading the table: `entityManager.clear()` after `saveAndFlush`
   makes the test load the row, so that it proves the mapping in both
   directions.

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

The second rule keeps `Pageable` and `Page` out of the services: a
repository method that returns a page takes plain numbers instead
(`@Query("select p from Product p order by p.name, p.id limit :limit offset :offset") List<Product> findPage(int limit, long offset);`).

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
   @Import({DatabaseConfiguration.class, OrderPersistenceAdapter.class})
   class OrderPersistenceAdapterTest {

       @Autowired
       OrderRepository orders;

       @Autowired
       TestEntityManager entityManager;

       @Test
       void storesAndRestoresAnOrder() {
           var order = …;

           orders.save(order);
           entityManager.flush();
           entityManager.clear();

           assertThat(orders.findById(order.id())).get().usingRecursiveComparison().isEqualTo(order);
       }
   }
   ```

   It works through the port interface and compares the restored
   aggregate with the saved one, ignoring the field that holds pending
   domain events if the aggregate has one
   (`.ignoringFields("<field>")`). `TestEntityManager` is
   `org.springframework.boot.jpa.test.autoconfigure.TestEntityManager`.
   Call `entityManager.flush()` and `entityManager.clear()` after every
   `save` the test reads back: without them `findById` returns the
   entity the adapter has just saved, nothing is written or read, and
   the test passes whatever the mapping says. Truncate instants to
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
(In a `modular-monolith` the class is created with the add-on, use
cases or not, as section 8 says; only the wrapping waits for them.)

Use cases carry no annotations; their transaction boundary is applied in
the configuration package. Follow
[java/use-case-wiring.md](java/use-case-wiring.md): create
`UseCaseTransactions`, and wrap every use case bean with `readWrite` or
`readOnly`, except one that calls another service over HTTP: it stays as
it is, and what it stores goes through a second use case. If
`UseCaseConfiguration` already declares the beans without a transaction
(the project had use cases before it had a database), wrap the existing
bean methods, with the same exception, and show the diff.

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

## 7. Base `vertical-slice`

Model classes are JPA entities that keep their own invariants, as in
`layered`: annotate them as section 5 shows. What changes is where they
live (see [java/layouts.md](java/layouts.md)):

| Piece | Package |
|---|---|
| Entity and repository used by one feature | `<base package>.features.<feature>`, package-private |
| Entity, repository and exceptions used by several features | `<base package>.shared.<concept>`, public |

Start in the feature. When a second feature needs the entity, move it
with its repository to `shared.<concept>` and show the move as a diff.

```java
package <base package>.shared.stock;

public interface StockItemRepository extends JpaRepository<StockItem, String> {
}
```

**Transactions.** The handler of each feature owns the transaction: its
method is annotated with `@Transactional`, or with
`@Transactional(readOnly = true)` when it only reads
(`org.springframework.transaction.annotation.Transactional`). Endpoints,
listeners and jobs never touch a repository; they call the handler.

```java
@Component
class CountStockHandler {

    private final StockItemRepository items;

    CountStockHandler(StockItemRepository items) {
        this.items = items;
    }

    @Transactional
    CountedStock count(String sku, int unitsOnHand) {
        var item = items.findById(sku).orElseGet(() -> new StockItem(sku));
        item.count(unitsOnHand);
        items.save(item);
        return new CountedStock(item.getSku(), item.getOnHand(), item.getReserved());
    }
}
```

A handler returns a record of the feature (or nothing), never the
entity: the entity stays inside the transaction.

For each table, one **migration** following
[java/migrations.md](java/migrations.md).

**Integration test.** One `@DataJpaTest` per entity, in the test package
that matches the entity's package, as in section 5: it proves the mapping
against the migrations. The handlers are covered by the feature's tests
(a test of the handler against the container database, and the
end-to-end test of `rest-api`).

### Architecture rules for `vertical-slice`

Append to `ArchitectureTest`:

```java
@ArchTest
static final ArchRule endpoints_do_not_access_data =
        noClasses().that().haveSimpleNameEndingWith("Endpoint")
                .should().dependOnClassesThat().areAssignableTo(Repository.class)
                .orShould().dependOnClassesThat().resideInAPackage("jakarta.persistence..")
                .allowEmptyShould(true);
```

`Repository` is `org.springframework.data.repository.Repository`.

## 8. Base `modular-monolith`

Hexagonal and layered modules were built with this section. A module
whose base is `vertical-slice` was built only by hand, as the start
state of the work on `add-messaging-consumer` and `add-scheduled-jobs`
inside modules: an entity and its repository in
`<base package>.<module>.shared.<concept>`, two handlers that use them,
one migration, a `@DataJpaTest` and the rule of section 7 appended to
the module's `ArchitectureTest`. **Not built yet:** this skill applied
cold to a vertical-slice module, and an entity that starts inside a
feature of a module.

The database, the migrations and the test container belong to the
project; the mappings and repositories belong to each module. See
[java/layouts.md](java/layouts.md) and horreo's ADR 0010.

**Once for the project:**

1. Sections 1 to 4 as they are. `DatabaseConfiguration`,
   `TestcontainersConfiguration` and `TestApplication` go in the base
   package of the test sources, once for all the modules.
2. The event publication registry of Spring Modulith, which stores the
   events published between modules in the publisher's transaction and
   marks them complete when their listener succeeds. Add the dependency
   (its version comes from the Spring Modulith bill of materials that
   `scaffold-project` added):

   ```xml
   <dependency>
     <groupId>org.springframework.modulith</groupId>
     <artifactId>spring-modulith-starter-jdbc</artifactId>
   </dependency>
   ```

   and its table, in the first migration
   (`V1__create_event_publication.sql`):

   ```sql
   create table event_publication (
       id                     uuid                     primary key,
       listener_id            text                     not null,
       event_type             text                     not null,
       serialized_event       text                     not null,
       publication_date       timestamp with time zone not null,
       completion_date        timestamp with time zone,
       status                 text,
       completion_attempts    integer,
       last_resubmission_date timestamp with time zone
   );

   create index event_publication_serialized_event_hash_idx on event_publication using hash (serialized_event);
   create index event_publication_by_completion_date_idx on event_publication (completion_date);
   ```

   Add to `application.yaml`:

   ```yaml
   spring:
     modulith:
       events:
         completion-mode: delete
         republish-outstanding-events-on-restart: true
   ```

   `delete` removes a publication once its listener has succeeded, so
   the table holds only what is pending. Republishing on restart
   delivers what a stopped instance left unfinished; module listeners
   must therefore tolerate receiving an event twice.

   With several instances, leave that property out and resubmit from a
   job instead: an instance that starts can publish again what another
   one is handling. No skill writes that job. Its method, with a ShedLock
   lock of its own, calls
   `FailedEventPublications.resubmit(ResubmissionOptions.defaults())`
   (`org.springframework.modulith.events`). Set also `published`,
   `processing` and `resubmitted` under
   `spring.modulith.events.staleness`, each longer than the slowest
   listener takes plus what an event may wait for a thread, because the
   time counts from the last publication, a resubmission included. They
   mark as failed what a stopped instance left, and without them the job
   does not see it. Each one marks only the events in its own state, so
   an event in the state of one left unset is never handled. Spring
   Modulith looks for them once a minute (`check-interval`, beside them).
   If they are shorter, an event that is waiting or still being handled
   is published again. An event whose listener keeps failing is tried on
   every run. This was run with two instances: an event that a killed one
   had left in its listener was handled once in each of five rounds, and
   so were, in one more, that event and another whose listener had not
   started.

   Storing a publication and completing it were observed when this
   reference was verified, and so was republishing after a restart, with
   one instance: an event whose listener was cut off and one whose
   listener had not started were both published again while the
   application started, and handled.

3. For hexagonal modules, `UseCaseTransactions` from
   [java/use-case-wiring.md](java/use-case-wiring.md), created once in
   `<base package>.shared.transaction` as a `public` class with `public`
   methods, also when no module has a use case yet: here the "skip" of
   section 6 covers only the wrapping of the beans, so the use cases
   generated later find the class. Each module's configuration class
   imports it. Beans that are not specific to a module, such as a
   `Clock`, go in a configuration class in
   `<base package>.shared.config`.

**For each module the add-on is applied to**, follow the section of the
module's base (5, 6 or 7) with `<base package>.<module>` in place of
`<base package>`, and with these differences:

- **One migration history.** All migrations stay in
  `src/main/resources/db/migration/`, numbered in one sequence.
- **Each table belongs to one module** and its name starts with the
  module name: `orders_order`, `inventory_stock_item`. A module never
  reads or joins another module's tables; it asks through the other
  module's API.
- **Entity and repository names are unique in the project.** JPA and
  Spring Data name them by class, whatever the package.
- Tests go in the module's test package and import
  `DatabaseConfiguration` from the base package. In a project without
  that class, they import `TestcontainersConfiguration`, as the tests of
  its other modules do.

### Architecture rules for `modular-monolith`

Append the rules of the module's base section to the `ArchitectureTest`
of each module, with the module's packages. `ModularityTest` needs no
change.

## 9. Build

```bash
./mvnw -B verify
```

Expected: the build passes with no new warnings (while there is no
migration yet, Flyway's "No migrations found" line is the one
exception), Flyway applies every migration in the container database, and the repository or adapter tests,
`ApplicationTests` and `ArchitectureTest` pass.

If Testcontainers reports that it cannot find a Docker environment, the
problem is the machine, not the project: tell the user that a container
runtime is needed for the integration tests.

## Without Python

Only the manifest steps use Python; follow
[manifest.md](manifest.md) to validate and record the add-on by hand.
