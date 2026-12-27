# Generating an aggregate in a Java project

How the model of [domain.md](domain.md) is written in Java, and where
each piece goes in each base. Package layouts are in
[java/layouts.md](java/layouts.md); migration rules in
[java/migrations.md](java/migrations.md).

`<base package>` is `project.base-package` from the manifest and
`<base package path>` the same with `/` instead of `.`. The examples use
a `Coupon` that takes a percentage off, expires and can be redeemed once.

What this skill writes on each base:

| Base | Model | Repository | With `persistence` |
|---|---|---|---|
| `hexagonal` | Framework-free root, id and value objects in the domain | Outbound port | Separate JPA entity and adapter, migration, adapter test |
| `layered` | Class in `model` that keeps its rules | Spring Data interface (only with `persistence`) | The same class mapped with JPA, migration, repository test |
| `vertical-slice` | Class in `shared.<concept>` or in a feature | Spring Data interface next to it (only with `persistence`) | The same class mapped with JPA, migration, repository test |
| `modular-monolith` | As the module's base says, inside the module package | As the module's base says | As the module's base says, with the module's table prefix |

Every base was built with the `persistence` add-on; in a
`modular-monolith`, inside hexagonal, layered (also the version of the
aggregate) and vertical-slice modules. The `clean` naming of `hexagonal`
was built too, applied cold to a new project. An aggregate named with a
Java keyword was built on `layered`, on `vertical-slice`, on `hexagonal`
with `cqrs` and the `ports-and-adapters` naming and without `cqrs` with
that naming and with `clean`, and inside a layered and a vertical-slice
module.

**Not built yet:** the output without `persistence` on any base; the
`onion` naming; an aggregate named with a Java keyword inside a hexagonal
module.

**Event sourcing:** not built yet. A new aggregate is generated as state
stored and converted with `add-event-sourcing` afterwards.

## Before you start

Run the build, make sure it passes, and note how many lines of its
output contain `WARN`, to compare at the end:

```bash
./mvnw -B verify
```

## 1. Conventions for every base

**Listings.** The listings below leave out the imports of the project's
own classes (`Coupon`, `CouponRepository` and so on); add them.
`DatabaseConfiguration` is in the base package of the test sources, so
every `@DataJpaTest` in another package imports it. If the project does
not have that class, its `@DataJpaTest` import
`TestcontainersConfiguration`, from the same package, like its other
tests. Where the project already has code of the same kind, its habits
win over the listings in everything that is not a rule of this reference:
documentation comments, explicit `@Column` names, the name of an order
column, the visibility of mapping classes. Two styles in one package are
worse than either.

**Out of scope.** No domain events are written here, even if the user
mentions them: `generate-domain-event` adds them to the aggregate later.
The `cqrs` add-on changes nothing for this skill.

**Names.** The root is the business noun (`Coupon`). Exceptions say which
rule was broken (`CouponAlreadyRedeemedException`,
`CouponExpiredException`) and extend `RuntimeException`. An argument that
is simply invalid (a blank code, a negative amount) raises
`InvalidValueException` with a message that states the rule:
[java/invalid-values.md](java/invalid-values.md) has the class, its
package, and what to do in a project that uses `IllegalArgumentException`.

**A name that is a Java keyword** (`Case`, `Package`, `Import`,
`Default`). The classes keep the business noun (`Case`,
`CaseRepository`), but no variable, parameter or package can be called
`case`: it does not compile. Put one word of the business before it, the
same one everywhere, and show it in the outline: the variable
`legalCase`, the package `shared.legalcase` of section 4 and, when the
table needs a prefix too, the table `legal_case`. Names that only
contain the word are fine (`cases`, `caseId`).

**Value objects** are records that validate in the compact constructor:

```java
/**
 * A percentage taken off a price: between 1 and 100.
 */
public record Discount(int percent) {

    public Discount {
        if (percent < 1 || percent > 100) {
            throw new InvalidValueException("A discount is between 1 and 100 percent");
        }
    }
}
```

Create one only for a value with a rule, an identity, or a real risk of
being confused with another value of the same type. A rule that is only
"not null" or "not blank" on a single field does not need a type: check
it where the aggregate is created. Name the type after the concept, not
after the aggregate (`Discount`, `Money`, `Quantity`), and use the
primitive the project already uses for that kind of value (`long` for
amounts in minor units).

**Creation.** The factory is named after what happens in the business
(`issue`, `place`, `request`). If the user did not say how the thing
comes to exist, ask for the verb with the other inputs. If the verb is a
Java keyword (`import`), the method takes the noun too (`importCoupon`),
and so does an operation. Where creation is a public constructor
(sections 3 and 4), the verb goes in its documentation comment.

**Rules that span several fields** (an end date not before the start
date) are checked by the root where the fields come in.

**Rules about the whole set** (no two coupons share a code, at most one
refund per return) cannot be checked by one object. Here they become a
`unique` constraint in the migration; the check that refuses or skips a
duplicate is written by `generate-use-case` in the use case that
creates the aggregate. Say so in the outline and in the summary.

**Other aggregates** are referred to by id. Reuse the id type of an
aggregate that lives in the same service, or in the same module of a
`modular-monolith` (`OrderId`); for something owned by another service
or module, hold the plain key. Several of them are a list of ids.

**Parts** of the aggregate (the lines of an order) are records named
after what they are (`OrderLine`, `ReturnLine`), validated in their
compact constructor like any value object, with their own test class
when they have rules.

**State.** Two states are a `boolean` (`closed`), or a nullable instant
when the moment matters (`redeemedAt`). Three or more, or any state the
user calls a status, are an enum named `<Aggregate>Status`, next to the
root. Say in the outline which state a
new aggregate starts in.

**Normalising.** When a rule says how a value is stored (in upper case,
without surrounding spaces), the model applies it where the value comes
in, and a test shows the stored form. Do not normalise anything the user
did not ask for.

**Exceptions for a rule shared by several operations** are one class
named after the rule (`RefundNotRequestedException`), not one per
operation.

**Time is passed in.** A method that needs the current time takes an
`Instant now` argument. The model never calls `Instant.now()`, so its
tests need no clock. A method that neither checks nor stores a time
takes none. A rule about days takes a `LocalDate today` instead.

**Collections** are copied on the way in (`List.copyOf`) and never
exposed in a modifiable form.

**No setters.** State changes through the operations the user listed.

**Unit tests** are plain JUnit with AssertJ, in the test package that
matches the class, named `<Class>Test`. One test per rule, named as a
sentence (`aRedeemedCouponCannotBeRedeemedAgain`). They build the
aggregate through its public factory or constructor, like any caller.

**Tables.** Singular, lowercase snake case, named after the root
(`coupon`); parts are `<root>_<part>` with a foreign key to the root. If
the name is an SQL reserved word (`order`, `user`, `group`, `case`),
prefix it (`customer_order`); a Java keyword that is not one (`package`,
`import`) stays as it is. Columns are the snake-case form of the field
names: Spring Boot maps `percentOff` to `percent_off` on its own, so no
`@Column` is needed for that. The migration declares `not null` for what
is required, a `check` for numeric ranges, for comparisons between
columns (`check (ends_on >= starts_on)`) and for the values of an enum,
and `unique` where the model promises uniqueness. A `unique` accepts the
same row twice when one of its columns is null: if one is optional, say
so in the outline, and when two rows without the value are the same
thing write `unique nulls not distinct (code, region)`, as
`generate-migration` does for a table that exists. In a new table that
was built on `hexagonal` without `cqrs`, on `layered` with it, on
`vertical-slice` and in a layered module. Rules about the content of a
text (not blank, a format) stay in the model, unless the user asks for
the database to hold them too.

A column that holds the id of another aggregate has **no foreign key**:
aggregates are stored and removed independently. Foreign keys are for
the parts of an aggregate, pointing at their root. If the user wants one
to an aggregate of the same service, or the same module, that is never
removed, write it; the storage test then stores the other one first.

A collection gets its own table, `<root>_<part>` (`order_line`) or, for
a list of ids of another aggregate, `<root>_<other>`
(`promotion_product`):

```sql
create table promotion_product (
    promotion_id uuid    not null references promotion (id),
    position     integer not null,
    product_id   uuid    not null,
    primary key (promotion_id, position)
);
```

The first column is `<root>_id`; the second is the order column, named
as the project's other collections name theirs, or `position`; then the
columns of the part, with their checks. The primary key is the root id
and the order column. Any `unique` over this table, of one column
(`sku`) or several (`order_id, sku`), ends in `deferrable initially
deferred`: Hibernate updates its rows one by one, and moving or removing
an element leaves a value twice for a moment. It is then checked at the
commit, where no `catch` of a use case sees it. So the model refuses a
value repeated in its list, and the use case checks one that another root
may hold. The storage test saves the aggregate again with two parts
swapped, with a `flush()` after each save.

**Java to SQL:**

| Java | PostgreSQL |
|---|---|
| `UUID` | `uuid` |
| `String` | `text`, or `varchar(n)` only when the model limits the length to `n` |
| `int` / `long` | `integer` / `bigint` |
| `boolean` | `boolean` |
| `Instant` | `timestamp with time zone` |
| `LocalDate` | `date` |
| `BigDecimal` | `numeric(p, s)` |
| enum, mapped with `@Enumerated(EnumType.STRING)` | `varchar(32)` with a `check (… in (…))` |

PostgreSQL keeps instants to the microsecond. Truncate them in test data
(`Instant.now().truncatedTo(ChronoUnit.MICROS)`) or a stored value will
not equal the original.

**Simultaneous changes.** Unless the user asked to leave it out, the class
mapped with JPA (the entity in `hexagonal`, the model class in the other
bases) has one more field after its id, and its table one more column,
also when the aggregate has no operation yet: the first one comes later,
and nothing would add the version then. The listings of sections 2 and 3
have both.

```java
@Version
private Long version;
```

```sql
version bigint not null default 0,
```

`Version` is `jakarta.persistence.Version`. Hibernate fills the field,
so it has no getter or setter and no other class changes: the domain and
the adapter of `hexagonal` do not know it. When the row changed after it
was read, the commit raises Spring's
`OptimisticLockingFailureException`. In the API, `generate-endpoint`
answers `409`; a consumer of the broker retries the message, and a job
does the work on its next run. A listener of another module's event has
no retry: the event stays pending until the application restarts or a
job resubmits it.

It protects a change that loads and saves in one transaction, which is
what `generate-use-case` writes. It does not see that a client decided
on data it had read earlier. In `hexagonal`, an aggregate with child
rows raises the version on every save, also when nothing changed.

Where the model class is the entity, `save` of a new object whose id
exists now fails on the primary key; without a version it overwrites the
stored one.

When the aggregate has an operation that changes it, add this test to
the integration test of the storage. It commits a
change while another transaction holds the same coupon. It is written for
`hexagonal`; where the model class is the entity, use `coupon.getId()`,
`UUID` for `CouponId`, no `.value()`, and move the line of the other test
that builds the coupon to a `newCoupon()` method. In a module the table
in the `delete` has the prefix of the module:

```java
@Autowired
TransactionTemplate transaction;

@Autowired
JdbcClient jdbc;

@Test
@Transactional(propagation = Propagation.NOT_SUPPORTED)
void aChangeOverAStaleCouponIsRefused() {
    var coupon = newCoupon();
    transaction.executeWithoutResult(status -> coupons.save(coupon));

    try {
        assertThatThrownBy(() -> transaction.executeWithoutResult(status -> {
            var stale = coupons.findById(coupon.id()).orElseThrow();
            CompletableFuture.runAsync(() -> transaction.executeWithoutResult(other -> redeem(coupon.id()))).join();
            stale.redeem(NOW);
            coupons.save(stale);
        })).isInstanceOf(OptimisticLockingFailureException.class);
    } finally {
        jdbc.sql("delete from coupon where id = :id").param("id", coupon.id().value()).update();
    }
}

private void redeem(CouponId id) {
    var coupon = coupons.findById(id).orElseThrow();
    coupon.redeem(NOW);
    coupons.save(coupon);
}
```

`assertThatThrownBy` is in `org.assertj.core.api.Assertions`,
`CompletableFuture` in `java.util.concurrent`, `Transactional` and
`Propagation` in
`org.springframework.transaction.annotation`, `TransactionTemplate` in
`org.springframework.transaction.support`, `JdbcClient` in
`org.springframework.jdbc.core.simple` and
`OptimisticLockingFailureException` in `org.springframework.dao`. This
test commits, so it deletes its row, and those of its parts first unless
their foreign key deletes them.

## 2. Base `hexagonal`

Package names depend on the manifest's `naming`; use the table in
[java/layouts.md](java/layouts.md). Below, *domain*, *outbound ports* and
*outbound adapters* are the roles in that table.

### The model

In the domain package, importing nothing but the JDK.

**Identity.** A record wrapping the key, so that ids of different
aggregates cannot be swapped:

```java
package <domain>;

import java.util.Objects;
import java.util.UUID;

/**
 * Identity of a coupon.
 */
public record CouponId(UUID value) {

    public CouponId {
        Objects.requireNonNull(value, "value");
    }

    public static CouponId newId() {
        return new CouponId(UUID.randomUUID());
    }
}
```

With a natural key, wrap that instead (`record Sku(String value)`) and
leave out `newId`.

**Root.** A final class with a private constructor, a factory named after
what happens in the business, a `restore` factory, the operations, and
accessors named like record components:

```java
package <domain>;

import java.time.Instant;
import java.util.Objects;

/**
 * Aggregate root: a coupon that takes a percentage off one order. It can be redeemed once, before it expires.
 */
public final class Coupon {

    private final CouponId id;
    private final String code;
    private final Discount discount;
    private final Instant expiresAt;
    private Instant redeemedAt;

    private Coupon(CouponId id, String code, Discount discount, Instant expiresAt, Instant redeemedAt) {
        this.id = Objects.requireNonNull(id, "id");
        this.code = Objects.requireNonNull(code, "code");
        this.discount = Objects.requireNonNull(discount, "discount");
        this.expiresAt = Objects.requireNonNull(expiresAt, "expiresAt");
        this.redeemedAt = redeemedAt;
    }

    /**
     * Issues a new coupon. Its code is not blank and it expires in the future.
     */
    public static Coupon issue(CouponId id, String code, Discount discount, Instant expiresAt, Instant now) {
        if (code == null || code.isBlank()) {
            throw new InvalidValueException("A coupon needs a code");
        }
        if (!expiresAt.isAfter(now)) {
            throw new InvalidValueException("A coupon must expire in the future");
        }
        return new Coupon(id, code, discount, expiresAt, null);
    }

    /**
     * Rebuilds a coupon from stored state. No rule is checked again.
     */
    public static Coupon restore(CouponId id, String code, Discount discount, Instant expiresAt, Instant redeemedAt) {
        return new Coupon(id, code, discount, expiresAt, redeemedAt);
    }

    public void redeem(Instant now) {
        if (redeemedAt != null) {
            throw new CouponAlreadyRedeemedException(id);
        }
        if (!now.isBefore(expiresAt)) {
            throw new CouponExpiredException(id);
        }
        redeemedAt = now;
    }

    public boolean redeemed() {
        return redeemedAt != null;
    }

    public CouponId id() {
        return id;
    }

    public String code() {
        return code;
    }

    public Discount discount() {
        return discount;
    }

    public Instant expiresAt() {
        return expiresAt;
    }

    /**
     * When the coupon was redeemed, or {@code null} if it has not been.
     */
    public Instant redeemedAt() {
        return redeemedAt;
    }
}
```

- Fields that never change are `final`.
- The private constructor only checks for nulls; business rules are in
  the factory and the operations, so `restore` can skip them.
- Parts of the aggregate (lines, items) are records or small classes in
  the same package, held in a `List` copied with `List.copyOf`.

**Exceptions**, in the domain package:

```java
package <domain>;

/**
 * Raised when a coupon that was already redeemed is redeemed again.
 */
public class CouponAlreadyRedeemedException extends RuntimeException {

    public CouponAlreadyRedeemedException(CouponId id) {
        super("Coupon " + id.value() + " was already redeemed");
    }
}
```

Do not create a `…NotFoundException` here: the first use case that loads
the aggregate adds it.

**Unit test**, in the test package of the domain:

```java
package <domain>;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class CouponTest {

    private static final Instant NOW = Instant.parse("2026-01-10T10:00:00Z");
    private static final Instant NEXT_WEEK = NOW.plus(Duration.ofDays(7));

    @Test
    void aCouponIsIssuedUnredeemed() {
        var coupon = Coupon.issue(CouponId.newId(), "WELCOME", new Discount(10), NEXT_WEEK, NOW);

        assertThat(coupon.redeemed()).isFalse();
    }

    @Test
    void aCouponMustExpireInTheFuture() {
        assertThatThrownBy(() -> Coupon.issue(CouponId.newId(), "WELCOME", new Discount(10), NOW, NOW))
                .isInstanceOf(InvalidValueException.class);
    }

    @Test
    void aRedeemedCouponCannotBeRedeemedAgain() {
        var coupon = Coupon.issue(CouponId.newId(), "WELCOME", new Discount(10), NEXT_WEEK, NOW);
        coupon.redeem(NOW);

        assertThatThrownBy(() -> coupon.redeem(NOW)).isInstanceOf(CouponAlreadyRedeemedException.class);
    }

    @Test
    void anExpiredCouponCannotBeRedeemed() {
        var coupon = Coupon.issue(CouponId.newId(), "WELCOME", new Discount(10), NEXT_WEEK, NOW);

        assertThatThrownBy(() -> coupon.redeem(NEXT_WEEK)).isInstanceOf(CouponExpiredException.class);
    }
}
```

A value object with a rule gets its own test class (`DiscountTest`).

### The repository port

In the outbound ports package, in domain types only:

```java
package <outbound ports>;

import java.util.Optional;

/**
 * Stores and loads coupon aggregates.
 */
public interface CouponRepository {

    void save(Coupon coupon);

    Optional<Coupon> findById(CouponId id);
}
```

The port stays in the outbound ports package with or without `cqrs`;
its `query` sub-package is for read ports that return views.

Without `persistence`, stop here: nothing implements the port yet. The
in-memory fake that use case tests need is written by
`generate-use-case`, with the first use case that uses the port.

### Storage (with `persistence`)

Four files in `<outbound adapters>.persistence`, all package-private, and
one migration. JPA never reaches the domain.

**Entity**, named `<Aggregate>Entity`, mirroring the stored state:

```java
package <outbound adapters>.persistence;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "coupon")
class CouponEntity {

    @Id
    private UUID id;

    @Version
    private Long version;

    private String code;

    private int percentOff;

    private Instant expiresAt;

    private Instant redeemedAt;

    public CouponEntity() {
        // for JPA
    }

    UUID getId() {
        return id;
    }

    void setId(UUID id) {
        this.id = id;
    }

    // a getter and a setter for every other field except the version, both package-private
}
```

Write every getter and setter out; the comment above only shortens this
listing. Value objects are stored as their plain values (`Discount` as
`percentOff`). An enum of the domain is used as it is, imported from the
domain package:

```java
@Enumerated(EnumType.STRING)
private RefundStatus status;
```

Parts of the aggregate are an `@ElementCollection` of an `@Embeddable`
class in the same package:

```java
@ElementCollection
@CollectionTable(name = "order_line", joinColumns = @JoinColumn(name = "order_id"))
@OrderColumn(name = "position")
private List<OrderLineEmbeddable> lines = new ArrayList<>();
```

with a getter, and a `replaceLines(List<OrderLineEmbeddable> newLines)`
method that clears the list and adds the new elements, instead of a
setter. The name in `@OrderColumn` is the order column of the collection
table in the migration (section 1): `position`, unless the project's
other collections name theirs differently. With `ddl-auto: validate` a
name that differs from the migration stops the application at startup
("Schema validation: missing column"). The embeddable is one more file
in the package. A list of ids of
another aggregate is mapped the same way, without an embeddable:

```java
@ElementCollection
@CollectionTable(name = "promotion_product", joinColumns = @JoinColumn(name = "promotion_id"))
@OrderColumn(name = "position")
@Column(name = "product_id")
private List<UUID> productIds = new ArrayList<>();
```

**Spring Data repository**:

```java
package <outbound adapters>.persistence;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

interface CouponJpaRepository extends JpaRepository<CouponEntity, UUID> {
}
```

**Adapter** implementing the port. It maps both ways and never lets an
entity out:

```java
package <outbound adapters>.persistence;

import java.util.Optional;
import org.springframework.stereotype.Component;

/**
 * Stores coupons in the database, mapping the aggregate to its JPA entity and back.
 */
@Component
class CouponPersistenceAdapter implements CouponRepository {

    private final CouponJpaRepository coupons;

    CouponPersistenceAdapter(CouponJpaRepository coupons) {
        this.coupons = coupons;
    }

    @Override
    public void save(Coupon coupon) {
        var entity = coupons.findById(coupon.id().value()).orElseGet(CouponEntity::new);
        entity.setId(coupon.id().value());
        entity.setCode(coupon.code());
        entity.setPercentOff(coupon.discount().percent());
        entity.setExpiresAt(coupon.expiresAt());
        entity.setRedeemedAt(coupon.redeemedAt());
        coupons.save(entity);
    }

    @Override
    public Optional<Coupon> findById(CouponId id) {
        return coupons.findById(id.value()).map(CouponPersistenceAdapter::toDomain);
    }

    private static Coupon toDomain(CouponEntity entity) {
        return Coupon.restore(new CouponId(entity.getId()), entity.getCode(), new Discount(entity.getPercentOff()),
                entity.getExpiresAt(), entity.getRedeemedAt());
    }
}
```

Loading the existing entity before copying keeps inserts and updates on
the same path.

**Migration**, numbered as [java/migrations.md](java/migrations.md) says:

```sql
create table coupon (
    id          uuid                     primary key,
    version     bigint                   not null default 0,
    code        text                     not null,
    percent_off integer                  not null check (percent_off between 1 and 100),
    expires_at  timestamp with time zone not null,
    redeemed_at timestamp with time zone
);
```

**Integration test**, in the matching test package. It works through the
port, empties the persistence context after each save and compares the
restored aggregate with the saved one:

```java
package <outbound adapters>.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;

@DataJpaTest
@Import({DatabaseConfiguration.class, CouponPersistenceAdapter.class})
class CouponPersistenceAdapterTest {

    private static final Instant NOW = Instant.now().truncatedTo(ChronoUnit.MICROS);

    @Autowired
    CouponRepository coupons;

    @Autowired
    TestEntityManager entityManager;

    @Test
    void storesAndRestoresACoupon() {
        var coupon = newCoupon();

        coupons.save(coupon);
        entityManager.flush();
        entityManager.clear();

        assertThat(coupons.findById(coupon.id())).get().usingRecursiveComparison().isEqualTo(coupon);
    }

    @Test
    void savingAgainUpdatesTheStoredCoupon() {
        var coupon = newCoupon();
        coupons.save(coupon);
        entityManager.flush();
        entityManager.clear();

        coupon.redeem(NOW);
        coupons.save(coupon);
        entityManager.flush();
        entityManager.clear();

        assertThat(coupons.findById(coupon.id())).get().extracting(Coupon::redeemedAt).isEqualTo(NOW);
    }

    private static Coupon newCoupon() {
        return Coupon.issue(CouponId.newId(), "WELCOME", new Discount(10), NOW.plus(Duration.ofDays(7)), NOW);
    }
}
```

Leave the second test out when the aggregate has no operation yet.

`entityManager.flush()` sends the pending statements to PostgreSQL and
`entityManager.clear()` empties the persistence context. The test runs
in one transaction, and without them `findById` hands back the entity
the adapter has just saved: no `insert` is sent and no row is read, so
the test passes whatever the mapping and the migration say. Call both
after every `save` whose result the test reads back, also before a
finder.

`DatabaseConfiguration` is the class `add-persistence` created in the
base package of the test sources (section 1 says what to import in a
project without it). If the aggregate has a field that
collects pending domain events, add `.ignoringFields("<field>")` to the
comparison.

## 3. Base `layered`

The model class is also the JPA entity, so one class holds the rules and
the mapping.

| Piece | Package |
|---|---|
| Root, value objects, exceptions for broken rules | `model` |
| Repository (with `persistence`) | `repository` |

`model` depends on nothing else in the project, so the exceptions its
classes throw live in `model` too. The `exception` package is for
application exceptions such as a `…NotFoundException`, which the first
service method that loads the aggregate adds.

**Root.** The id is the key type itself, not a wrapper: `UUID`, or the
type of the natural key (a `String` code, with its rules checked in the
constructor, a `JpaRepository<Warehouse, String>` and exceptions that
take the `String`). Accessors are getters, because JPA and the mappers of the upper layers
expect them:

```java
package <base package>.model;

import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * A coupon that takes a percentage off one order. It can be redeemed once, before it expires.
 */
@Entity
@Table(name = "coupon")
public class Coupon {

    @Id
    private UUID id;

    @Version
    private Long version;

    private String code;

    @Embedded
    private Discount discount;

    private Instant expiresAt;

    private Instant redeemedAt;

    protected Coupon() {
        // for JPA
    }

    public Coupon(UUID id, String code, Discount discount, Instant expiresAt, Instant now) {
        if (code == null || code.isBlank()) {
            throw new InvalidValueException("A coupon needs a code");
        }
        if (!expiresAt.isAfter(now)) {
            throw new InvalidValueException("A coupon must expire in the future");
        }
        this.id = Objects.requireNonNull(id, "id");
        this.code = code;
        this.discount = Objects.requireNonNull(discount, "discount");
        this.expiresAt = expiresAt;
    }

    public void redeem(Instant now) {
        if (redeemedAt != null) {
            throw new CouponAlreadyRedeemedException(id);
        }
        if (!now.isBefore(expiresAt)) {
            throw new CouponExpiredException(id);
        }
        redeemedAt = now;
    }

    public boolean isRedeemed() {
        return redeemedAt != null;
    }

    public UUID getId() {
        return id;
    }

    public String getCode() {
        return code;
    }

    public Discount getDiscount() {
        return discount;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public Instant getRedeemedAt() {
        return redeemedAt;
    }
}
```

The protected constructor is how JPA rebuilds the object, so no
`restore` factory is needed.

**Value objects** are records, annotated with `@Embeddable` when the
project has `persistence`. A record with one component names its column
with `@Column`, after what the value means in the root (`percent_off`,
`capacity`), because the component name alone (`percent`, `units`) says
too little in a table:

```java
package <base package>.model;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

/**
 * A percentage taken off a price: between 1 and 100.
 */
@Embeddable
public record Discount(@Column(name = "percent_off") int percent) {

    public Discount {
        if (percent < 1 || percent > 100) {
            throw new InvalidValueException("A discount is between 1 and 100 percent");
        }
    }
}
```

Parts of the aggregate are `@Embeddable` records in an
`@ElementCollection`, and a list of ids of another aggregate is an
`@ElementCollection` of `UUID`, both as shown in section 2. The
constructor copies the list in (`List.copyOf`) and the getter hands out
a copy (`List.copyOf(productIds)`): after loading, the field holds
Hibernate's own collection. The repository test asserts the collection
too, in order.

**Without `persistence`**, write the same classes without the
`jakarta.persistence` annotations, the version and the protected
constructor, and no repository. `add-persistence` maps them later.

**Unit test** in the `model` test package, as in section 2, building the
object with its public constructor.

**Repository** (with `persistence`):

```java
package <base package>.repository;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CouponRepository extends JpaRepository<Coupon, UUID> {
}
```

**Migration** as in section 2.

**Integration test** in the `repository` test package:

```java
package <base package>.repository;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;

@DataJpaTest
@Import(DatabaseConfiguration.class)
class CouponRepositoryTest {

    private static final Instant NOW = Instant.now().truncatedTo(ChronoUnit.MICROS);

    @Autowired
    CouponRepository coupons;

    @Autowired
    TestEntityManager entityManager;

    @Test
    void storesAndLoadsACoupon() {
        var coupon = new Coupon(UUID.randomUUID(), "WELCOME", new Discount(10), NOW.plus(Duration.ofDays(7)), NOW);
        coupon.redeem(NOW);
        coupons.saveAndFlush(coupon);
        entityManager.clear();

        assertThat(coupons.findById(coupon.getId())).get().satisfies(loaded -> {
            assertThat(loaded.getDiscount()).isEqualTo(new Discount(10));
            assertThat(loaded.getRedeemedAt()).isEqualTo(NOW);
        });
    }
}
```

Clearing the entity manager makes `findById` read the row back instead
of returning the instance the persistence context already holds, so the
test exercises the mapping in both directions.

## 4. Base `vertical-slice`

The model class is the JPA entity: the root, its value objects and the
natural-key and `persistence` notes of section 3 apply as written. What
changes is where everything lives, exceptions included:

| Where | When | Visibility |
|---|---|---|
| `<base package>.shared.<concept>` | Default. Several features will use it (creating it and reading it are already two) | Public class, public repository |
| `<base package>.features.<feature>` | The user says only one feature will ever touch it | Package-private |

`<concept>` is the aggregate's name in lowercase (`shared.coupon`), with
a word before it if that is a Java keyword (`shared.legalcase`; section 1,
*A name that is a Java keyword*). The root, its value objects, its
exceptions and its repository all go in that one package. A new
`shared.<concept>` package gets a `package-info.java`:

```java
/**
 * Coupons: the model, its rules and its repository, shared by the features that work with coupons.
 */
package <base package>.shared.coupon;
```

```java
package <base package>.shared.coupon;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CouponRepository extends JpaRepository<Coupon, UUID> {
}
```

The unit test and the `@DataJpaTest` of section 3 go in the test package
that matches the entity's package.

No handler, endpoint or listener is written here: each of those is a
feature, added with `generate-use-case`, `generate-endpoint` or
`generate-event-handler`.

## 5. Base `modular-monolith`

Ask which module the aggregate belongs to, read that module's `base` in
the manifest's `[[modules]]` (`horreo_manifest.py get modules` prints
them all), and follow section 2, 3 or 4 with `<base package>.<module>`
in place of `<base package>`. A hexagonal module without a `naming` uses
`ports-and-adapters`. The differences:

- **The aggregate is internal to the module.** It goes in the module's
  domain or model package, never in the module package itself, which is
  the public API. Other modules refer to it by id, as a plain `UUID` (or
  the natural key) in the interfaces and events they see.
- **Tables carry the module name as a prefix**: `orders_coupon`,
  `orders_coupon_line`.
- **JPA entity and Spring Data repository names are unique in the
  project**, whatever their package. Before writing them, search all
  modules for the names:

  ```bash
  grep -rlE "(class|interface) (CouponEntity|CouponJpaRepository|CouponRepository)\b" src/main/java
  ```

  An outbound port and a Spring Data interface in another module with
  the same simple name do not clash; two Spring Data interfaces do, and
  so do two `@Entity` classes. On a clash, prefix the new ones with the
  module name. In a layered or vertical-slice module the root class is
  itself the `@Entity`, so search for its name as well. Check the other
  new class names against the module too.
- **One migration history** for the project, in
  `src/main/resources/db/migration/`.
- **`DatabaseConfiguration` is in the base package** of the test
  sources; the module's tests import it from there.

## 6. Build

```bash
./mvnw -B verify
```

Expected: the build passes and its output has no line containing `WARN`
that was not there before; the new unit tests, the
integration test (with `persistence`) and `ArchitectureTest` pass, and
Flyway applies the new migration in the container database.

With several aggregates in one run, this build runs once, after the
last. After each one, run its tests and the architecture tests, for
example `./mvnw -B test -Dtest='Coupon*Test,DiscountTest,ArchitectureTest'`
(`Coupon*Test` includes the one of its repository or adapter).

If Hibernate reports a schema-validation error at startup, the mapping
and the migration disagree: compare column names and types, and fix
whichever is wrong. Do not change `ddl-auto`.

If Testcontainers reports that it cannot find a Docker environment, the
problem is the machine, not the project: tell the user that a container
runtime is needed for the integration tests.

## Without Python

Only reading the manifest uses Python; follow [manifest.md](manifest.md)
to read it by hand.
