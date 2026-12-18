# Generating a use case in a Java project

Where a use case goes in each base, and how it is tested and wired.
Package layouts are in [java/layouts.md](java/layouts.md); the modelling
rules in [domain.md](domain.md).

`<base package>` is `project.base-package` from the manifest. The
examples continue with a `Coupon` aggregate: `RedeemCoupon` is a command
and `GetCoupon` a query.

What this skill writes on each base:

| Base | Entry point | Logic | Test |
|---|---|---|---|
| `hexagonal` | Inbound port and input record | Use case class without annotations, registered in the configuration package | Unit test with in-memory fakes of the outbound ports |
| `layered` | A public method of a service | The same method | Test of the service against the container database |
| `vertical-slice` | A new feature package | `<Feature>Handler` | Test of the handler against the container database |
| `modular-monolith` | As the module's base says, inside the module package | As the module's base says | As the module's base says |

Built: commands (creating and changing) on every base, with
`persistence`; queries in `hexagonal` with `cqrs`; commands in
`hexagonal` with the `clean` naming, without `cqrs`; hexagonal and
layered modules of a `modular-monolith`, without `cqrs`.

**Not built yet:** a use case left unregistered because its port has no
adapter (no `persistence`); `cqrs` on `layered` and `vertical-slice`; a
query on those two bases; the `onion` naming; modules whose base is
`vertical-slice`.

## Before you start

Run the build, make sure it passes, and note how many lines of its
output contain `WARN`, to compare at the end:

```bash
./mvnw -B verify
```

## 1. Conventions for every base

**Listings.** The listings below leave out the imports of the project's
own classes; add them. Where the project already has code of the same
kind, match its style in what the listings leave open.

**Names.** A use case is a verb and a noun: `RedeemCoupon`,
`FindOpenRefunds`. Everything it brings carries that name.

**A command** changes state. Its shape is always the same three steps:

```java
var coupon = coupons.findById(id).orElseThrow(() -> new CouponNotFoundException(id));
coupon.redeem(clock.instant());
coupons.save(coupon);
```

If a fourth step appears that decides something (an `if` on the
aggregate's state, a calculation), it belongs in the aggregate: add a
method there, with a unit test in the aggregate's test class, and call
it. Show that change as a diff.

**A command that creates** builds the aggregate through its factory or
constructor, saves it and returns its id (or, on the bases whose
handlers and services return data, what was stored):

```java
var coupon = Coupon.issue(CouponId.newId(), command.code(), command.discount(), command.expiresAt(), clock.instant());
coupons.save(coupon);
return coupon.id();
```

**Rules about the whole set.** "No two coupons share a code" cannot be
checked by one coupon. The use case asks the repository before saving
and raises `<Aggregate>AlreadyExistsException` (or a name that states
the rule), which lives where the base section says:

```java
if (coupons.existsByCode(command.code())) {
    throw new CouponAlreadyExistsException(command.code());
}
```

- Add the finder to the repository if it is missing, everywhere the
  repository is implemented.
- Compare with the value **as the aggregate stores it**. If the model
  normalises the value (upper case, trimmed), build the aggregate first
  and check with its accessor, and normalise the same way in every use
  case that looks the aggregate up by that value.
- Saving an object whose id already exists overwrites the stored one;
  with a natural key this check is what prevents it.
- When the user wants a repeat to change nothing instead of failing (a
  reaction to an event that may arrive twice), the use case returns
  without saving and its port returns nothing.
- A finder added for this is covered in the repository's integration
  test, with a row that matches and one that does not.
- Two requests can pass the check at the same time. Tell the user that
  only a `unique` constraint closes that gap, and name
  `generate-migration` if the table has none.

**A query** reads and maps. It never calls a method that changes state.

**Time.** A use case that needs the current time takes a
`java.time.Clock` in its constructor and passes `clock.instant()` to the
model (`LocalDate.now(clock)` when the model's rule is about days). Tests use `Clock.fixed(…)`.

**Not found.** Loading by id something that does not exist raises
`<Aggregate>NotFoundException`, a `RuntimeException` whose message names
the id. Create it if it does not exist, where the base section says.
With the `rest-api` add-on, check the project's `ProblemDetailsHandler`:
if it has no method for an exception this use case can raise (the
not-found one, or a rule of the aggregate), tell the user that
`generate-endpoint` maps it when the use case is exposed.

**One aggregate.** A command saves one aggregate. See rule 4 of
[domain.md](domain.md). Checking first that another aggregate exists
(the order a refund is for) is reading, and belongs in the use case:
load it through its repository and raise its not-found exception.

**Several runs in a row.** The green build that ended the previous run
is the starting build of the next one.

## 2. Base `hexagonal`

Package names depend on the manifest's `naming`; use the table in
[java/layouts.md](java/layouts.md). Below, *inbound ports*, *outbound
ports*, *use cases*, *domain* and *configuration* are the roles in that
table.

| Piece | Without `cqrs` | With `cqrs`, command | With `cqrs`, query |
|---|---|---|---|
| Port | `<inbound ports>.<Name>UseCase` | `<inbound ports>.command.<Name>UseCase` | `<inbound ports>.query.<Name>Query` |
| Input record | `<inbound ports>.<Name>Command`, for a use case that changes state | `<inbound ports>.command.<Name>Command` | Plain arguments |
| Class | `<use cases>.<Name>Service` | `<use cases>.command.<Name>Service` | `<use cases>.query.<Name>Service` |
| Result of a read | The aggregate, or a record next to the port | — | `<inbound ports>.query.<Thing>View` |

The listings below are written for a project with `cqrs`. Without it,
drop the `.command` and `.query` segment from their package lines, as
the table says.

### A command

**Port and input**, in domain types:

```java
package <inbound ports>.command;

/**
 * Redeems a coupon.
 */
public interface RedeemCouponUseCase {

    void redeem(RedeemCouponCommand command);
}
```

```java
package <inbound ports>.command;

/**
 * Input of {@link RedeemCouponUseCase}.
 */
public record RedeemCouponCommand(CouponId couponId) {
}
```

The method is the verb of the use case. It returns nothing, or the id of
what it created (`CouponId issue(IssueCouponCommand command)`); the use
case generates that id (`CouponId.newId()`). The command's fields are
the domain's types wherever the domain has one: id types for ids, value
objects for values (`Discount`, not `int`). The adapter that builds the
command builds them, so an invalid value is refused at the edge. A record
that holds a list copies it in its compact constructor
(`lines = List.copyOf(lines);`).

**Use case class.** Public, because the configuration package builds it;
no annotations:

```java
package <use cases>.command;

import java.time.Clock;

/**
 * Redeems a coupon and stores it.
 */
public class RedeemCouponService implements RedeemCouponUseCase {

    private final CouponRepository coupons;
    private final Clock clock;

    public RedeemCouponService(CouponRepository coupons, Clock clock) {
        this.coupons = coupons;
        this.clock = clock;
    }

    @Override
    public void redeem(RedeemCouponCommand command) {
        var coupon = coupons.findById(command.couponId())
                .orElseThrow(() -> new CouponNotFoundException(command.couponId()));
        coupon.redeem(clock.instant());
        coupons.save(coupon);
    }
}
```

**Not found**, in the domain package, like the exception of a rule about
the whole set:

```java
package <domain>;

/**
 * Raised when a coupon is looked up by an id that does not exist.
 */
public class CouponNotFoundException extends RuntimeException {

    public CouponNotFoundException(CouponId id) {
        super("Coupon " + id.value() + " does not exist");
    }
}
```

**Domain events.** If the aggregate records events (it has a
`pullEvents()` method) and the project already has an outbound port that
publishes them, the use case takes that port and calls it after saving,
as the existing use cases do:

```java
coupons.save(coupon);
events.publish(coupon.pullEvents());
```

Do not introduce events here; that is `generate-domain-event`.

### Fakes

Every outbound port a use case takes has an in-memory fake in the test
sources, shared by all use case tests. They live in the test package
that is the parent of the ports and use cases (`application` for
`ports-and-adapters`, `usecase` for `clean`, `core.application` for
`onion`) and are public. Reuse the ones that exist; create the missing
ones:

```java
package <base package>.application;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Fake of {@link CouponRepository} for use case tests.
 */
public class InMemoryCouponRepository implements CouponRepository {

    private final Map<CouponId, Coupon> coupons = new LinkedHashMap<>();

    @Override
    public void save(Coupon coupon) {
        coupons.put(coupon.id(), coupon);
    }

    @Override
    public Optional<Coupon> findById(CouponId id) {
        return Optional.ofNullable(coupons.get(id));
    }
}
```

A fake implements every method of the port with real behaviour (a finder
filters the map by the same condition its name states), and may offer
one accessor of its own for tests to look at what it holds. A port that only
sends something out gets a recording fake: it keeps what it was given in
a list and exposes it. When a method is added to a port, add it to its
fake in the same change.

### Test of a command

In the test package of the use case, named `<Class>Test`. No Spring, no
mocks:

```java
package <use cases>.command;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class RedeemCouponServiceTest {

    private final InMemoryCouponRepository coupons = new InMemoryCouponRepository();
    private final Clock clock = Clock.fixed(Instant.parse("2026-01-10T10:00:00Z"), ZoneOffset.UTC);
    private final RedeemCouponService service = new RedeemCouponService(coupons, clock);

    @Test
    void redeemsAnExistingCoupon() {
        var coupon = Coupon.issue(CouponId.newId(), "WELCOME", new Discount(10),
                clock.instant().plus(Duration.ofDays(7)), clock.instant());
        coupons.save(coupon);

        service.redeem(new RedeemCouponCommand(coupon.id()));

        assertThat(coupons.findById(coupon.id())).get().extracting(Coupon::redeemedAt).isEqualTo(clock.instant());
    }

    @Test
    void failsForAnUnknownCoupon() {
        assertThatThrownBy(() -> service.redeem(new RedeemCouponCommand(CouponId.newId())))
                .isInstanceOf(CouponNotFoundException.class);
    }
}
```

Test the orchestration, not the rules again: one test for the successful
path that checks what was stored, one for "not found", and one for each
refusal that the use case itself adds. The rules of the aggregate are
covered in its own test.

### A query

**With `cqrs`**, the query does not go through the aggregate. It has a
port that returns a view, a read port that fetches it, and a class that
connects the two:

```java
package <inbound ports>.query;

import java.util.Optional;
import java.util.UUID;

/**
 * Answers with the current state of one coupon.
 */
public interface GetCouponQuery {

    Optional<CouponView> get(UUID couponId);
}
```

```java
package <inbound ports>.query;

import java.time.Instant;
import java.util.UUID;

/**
 * A coupon as its readers see it.
 */
public record CouponView(UUID id, String code, int percentOff, Instant expiresAt, boolean redeemed) {
}
```

Everything in the query ports package is written with JDK types only; an
architecture rule checks it. Ids become `UUID`, value objects their
plain value (`long amountCents`), enums their name as a `String`. Reuse a view that already has what the
caller needs.

The read port, in `<outbound ports>.query`, named after what it returns
in the plural. Add a method to it if it exists:

```java
package <outbound ports>.query;

import java.util.Optional;
import java.util.UUID;

/**
 * Reads coupons as views, without building the aggregate.
 */
public interface CouponViews {

    Optional<CouponView> findById(UUID couponId);
}
```

```java
package <use cases>.query;

import java.util.Optional;
import java.util.UUID;

/**
 * Reads one coupon.
 */
public class GetCouponService implements GetCouponQuery {

    private final CouponViews views;

    public GetCouponService(CouponViews views) {
        this.views = views;
    }

    @Override
    public Optional<CouponView> get(UUID couponId) {
        return views.findById(couponId);
    }
}
```

A query that returns one thing returns an `Optional`; whoever calls it
decides what "missing" means. A query that returns many returns a
`List`.

Its test passes the read port as a lambda or a small map; no shared fake
is needed for a port with one method:

```java
class GetCouponServiceTest {

    @Test
    void returnsTheViewFromTheReadPort() {
        var view = new CouponView(UUID.randomUUID(), "WELCOME", 10, Instant.parse("2026-01-17T10:00:00Z"), false);
        var views = Map.of(view.id(), view);
        var service = new GetCouponService(id -> Optional.ofNullable(views.get(id)));

        assertThat(service.get(view.id())).contains(view);
        assertThat(service.get(UUID.randomUUID())).isEmpty();
    }
}
```

With `persistence`, the read port needs an adapter, in
`<outbound adapters>.persistence` next to the aggregate's adapter,
reading the JPA entity and mapping it straight to the view:

```java
package <outbound adapters>.persistence;

import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Reads coupons straight from their stored state into views.
 */
@Component
class CouponViewsAdapter implements CouponViews {

    private final CouponJpaRepository coupons;

    CouponViewsAdapter(CouponJpaRepository coupons) {
        this.coupons = coupons;
    }

    @Override
    public Optional<CouponView> findById(UUID couponId) {
        return coupons.findById(couponId).map(CouponViewsAdapter::toView);
    }

    private static CouponView toView(CouponEntity entity) {
        return new CouponView(entity.getId(), entity.getCode(), entity.getPercentOff(), entity.getExpiresAt(),
                entity.getRedeemedAt() != null);
    }
}
```

Cover it in the aggregate's existing persistence test: add the adapter
to its `@Import`, inject the read port and add a test that saves an
aggregate through the repository port and reads its view.

**Without `cqrs`**, a reading use case is a `<Name>UseCase` in the
inbound ports package like any other. It may load the aggregate through
its repository and return it, raising `<Aggregate>NotFoundException`
when it is missing:

```java
public interface GetCouponUseCase {

    Coupon get(CouponId id);
}
```

Its test uses the same fakes as a command.

### Wiring

Follow [java/use-case-wiring.md](java/use-case-wiring.md): one bean in
`UseCaseConfiguration`, typed as the port, through
`UseCaseTransactions.readWrite` for a use case that changes state and
`readOnly` for one that only reads. That file also says what to do
without `persistence`, and when a use case cannot be registered yet
because one of its ports has no adapter. Say in the summary which case
applied.

## 3. Base `layered`

A use case is one public method of a service in `service`.

| | Without `cqrs` | With `cqrs` |
|---|---|---|
| Class for a command | `service.<Aggregate>Service` | `service.command.<Aggregate>CommandService` |
| Class for a query | `service.<Aggregate>Service` | `service.query.<Aggregate>QueryService` |
| Result of a query | The model object | A `…View` record in `service.query` |

The method is the use case's verb, with what distinguishes it when the
service has several of the same verb: `LaunchPromotion` is
`PromotionService.launch`, `EndPromotionEarly` is `endEarly`. A use case
"already exists" when the service has that method. Add the method to the
service if it exists (show the diff); otherwise create the service:

```java
package <base package>.service;

import java.time.Clock;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Operations on coupons. Each public method is one use case and one transaction.
 */
@Service
public class CouponService {

    private final CouponRepository coupons;
    private final Clock clock;

    public CouponService(CouponRepository coupons, Clock clock) {
        this.coupons = coupons;
        this.clock = clock;
    }

    @Transactional
    public Coupon redeem(UUID id) {
        var coupon = get(id);
        coupon.redeem(clock.instant());
        return coupon;
    }

    @Transactional(readOnly = true)
    public Coupon get(UUID id) {
        return coupons.findById(id).orElseThrow(() -> new CouponNotFoundException(id));
    }
}
```

- A method that changes state is `@Transactional`; one that only reads
  is `@Transactional(readOnly = true)`.
- A loaded entity that is changed inside the transaction is saved when
  the transaction commits; `save` is needed only for a new object.
- A creation generates the id and returns what `save` returns:

  ```java
  @Transactional
  public Coupon issue(String code, int percentOff, Instant expiresAt) {
      return coupons.save(new Coupon(UUID.randomUUID(), code, new Discount(percentOff), expiresAt, clock.instant()));
  }
  ```

- Other methods return the model object when the caller needs it, and
  nothing otherwise.
- If the method needs to load by id and the service has no method for
  that, load inline with `findById(…).orElseThrow(…)`; do not add a
  public `get` that nobody asked for.
- A rule-specific exception the service raises (a duplicate) goes in
  `exception`, like the not-found one.
- Arguments are plain values (ids, strings, numbers), not HTTP types:
  `dto` belongs to the controllers.
- `CouponNotFoundException` goes in `exception`.
- If the service takes a `Clock` and the project declares none, add a
  configuration class in `config`:

  ```java
  package <base package>.config;

  import java.time.Clock;
  import org.springframework.context.annotation.Bean;
  import org.springframework.context.annotation.Configuration;

  /**
   * The clock the services read the time from.
   */
  @Configuration(proxyBeanMethods = false)
  class ClockConfiguration {

      @Bean
      Clock clock() {
          return Clock.systemUTC();
      }
  }
  ```

**Test**, in the `service` test package. With `persistence` it runs the
service against the container database, because the repository is a
Spring Data interface and a fake of it would test nothing:

```java
package <base package>.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;

@DataJpaTest
@Import({TestcontainersConfiguration.class, CouponService.class, CouponServiceTest.FixedClock.class})
class CouponServiceTest {

    private static final Instant NOW = Instant.now().truncatedTo(ChronoUnit.MICROS);

    @Autowired
    CouponService service;

    @Autowired
    CouponRepository coupons;

    @Test
    void redeemsAnExistingCoupon() {
        var coupon = coupons.saveAndFlush(
                new Coupon(UUID.randomUUID(), "WELCOME", new Discount(10), NOW.plus(Duration.ofDays(7)), NOW));

        service.redeem(coupon.getId());

        assertThat(coupons.findById(coupon.getId())).get().extracting(Coupon::getRedeemedAt).isEqualTo(NOW);
    }

    @Test
    void failsForAnUnknownCoupon() {
        assertThatThrownBy(() -> service.redeem(UUID.randomUUID())).isInstanceOf(CouponNotFoundException.class);
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class FixedClock {

        @Bean
        Clock clock() {
            return Clock.fixed(NOW, ZoneOffset.UTC);
        }
    }
}
```

Leave out `FixedClock` when the service takes no clock. Each test runs in
a transaction that is rolled back.

Inside that transaction `findById` returns the same object the service
just saved or changed, so asserting on it proves nothing about what was
written. To assert on what is stored (after a creation, or after a
method that returns nothing), inject a `TestEntityManager`
(`org.springframework.boot.jpa.test.autoconfigure.TestEntityManager`),
and call `entityManager.flush()` and `entityManager.clear()` between the
call and the assertion, so that the row is read back.

Without `persistence` the service has no repository to call; write a
plain unit test that builds the service with `new`.

## 4. Base `vertical-slice`

A use case is a feature: a new package `<base package>.features.<feature>`,
where `<feature>` is the use case name in lowercase without separators
(`redeemcoupon`). Everything in it is package-private.

| Piece | Name |
|---|---|
| Handler | `<Feature>Handler`; with `cqrs`, `<Feature>CommandHandler` or `<Feature>QueryHandler` |
| Result | A record named after what it holds (`RedeemedCoupon`); with `cqrs`, a query returns a `…View` record |

```java
package <base package>.features.redeemcoupon;

import java.time.Clock;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Redeems a coupon.
 */
@Component
class RedeemCouponHandler {

    private final CouponRepository coupons;
    private final Clock clock;

    RedeemCouponHandler(CouponRepository coupons, Clock clock) {
        this.coupons = coupons;
        this.clock = clock;
    }

    @Transactional
    RedeemedCoupon redeem(UUID id) {
        var coupon = coupons.findById(id).orElseThrow(() -> new CouponNotFoundException(id));
        coupon.redeem(clock.instant());
        return new RedeemedCoupon(coupon.getId(), coupon.getRedeemedAt());
    }
}
```

```java
package <base package>.features.redeemcoupon;

import java.time.Instant;
import java.util.UUID;

record RedeemedCoupon(UUID id, Instant redeemedAt) {
}
```

- The handler takes plain values (ids, strings, numbers) or a record of
  the feature, and returns a record of the feature, or nothing; never
  the entity, which stays inside the transaction.
- A handler that changes state is `@Transactional`; one that only reads
  is `@Transactional(readOnly = true)`.
- A loaded entity that is changed is saved when the transaction commits;
  `save` is needed only for a new object.
- The model must be reachable. If the entity is in `shared.<concept>`,
  use it. If it is package-private in another feature, this is the
  second feature that needs it: move it, with its repository and
  exceptions, to `shared.<concept>`, make them public, and show the move
  as a diff.
- `CouponNotFoundException` goes next to the entity, in
  `shared.<concept>`: several features will raise it. An exception only
  this feature can raise (a duplicate on creation) stays in the feature,
  package-private.
- If the handler takes a `Clock` and the project declares none, add
  `ClockConfiguration` (shown in section 3) in
  `<base package>.shared.config`.

**Test**, in the feature's test package, against the container database:

```java
@DataJpaTest
@Import({TestcontainersConfiguration.class, RedeemCouponHandler.class, RedeemCouponHandlerTest.FixedClock.class})
class RedeemCouponHandlerTest {

    private static final Instant NOW = Instant.now().truncatedTo(ChronoUnit.MICROS);

    @Autowired
    RedeemCouponHandler handler;

    @Autowired
    CouponRepository coupons;

    @Test
    void redeemsAnExistingCoupon() {
        var coupon = coupons.saveAndFlush(
                new Coupon(UUID.randomUUID(), "WELCOME", new Discount(10), NOW.plus(Duration.ofDays(7)), NOW));

        assertThat(handler.redeem(coupon.getId())).isEqualTo(new RedeemedCoupon(coupon.getId(), NOW));
    }

    @Test
    void failsForAnUnknownCoupon() {
        assertThatThrownBy(() -> handler.redeem(UUID.randomUUID())).isInstanceOf(CouponNotFoundException.class);
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class FixedClock {

        @Bean
        Clock clock() {
            return Clock.fixed(NOW, ZoneOffset.UTC);
        }
    }
}
```

with the imports of the test in section 3, and its note on
`TestEntityManager` for a handler that returns nothing.

A handler on its own is not reachable from outside. Say so in the
summary and name the skill that gives it a trigger: `generate-endpoint`
for HTTP, `generate-event-handler` for an event.

## 5. Base `modular-monolith`

Ask which module the use case belongs to, read that module's `base` in
the manifest's `[[modules]]` (`horreo_manifest.py get modules` prints
them all; a hexagonal module without a `naming` uses
`ports-and-adapters`), and follow section 2, 3 or 4 with
`<base package>.<module>` in place of `<base package>`. The differences:

- **Hexagonal modules.** `UseCaseTransactions` is the public class in
  `<base package>.shared.transaction`; the module's
  `UseCaseConfiguration` imports it. See the last section of
  [java/use-case-wiring.md](java/use-case-wiring.md).
- **The `Clock`** and other beans that belong to no module are declared
  once in `<base package>.shared.config`. Do not declare another in a
  module. If none exists, create `ClockConfiguration` there, from the
  listing in section 3 with that package.
- **`@Bean` method names are global.** Search the other modules'
  configuration classes for the name before adding one.
- **The error handler** to check is the module's own
  `ProblemDetailsHandler`, not the one in `shared.web`.
- **Ids owned by another module** are plain `UUID`s in the command.
- **A use case never reaches into another module.** If it needs
  something another module owns, it asks through that module's public
  API, as [java/layouts.md](java/layouts.md) describes: in a hexagonal
  module, an outbound port implemented by an adapter in
  `<outbound adapters>.<other module>`.
- **A use case that other modules must call** is exposed by an interface
  in the module package, written with JDK types, and implemented where
  [java/layouts.md](java/layouts.md) says for the module's base (in a
  hexagonal module, an inbound adapter in `<inbound adapters>.api` that
  calls the inbound port). Add it only if the user asked for that.
- **Tests** import `TestcontainersConfiguration` from the base package.

## 6. Build

```bash
./mvnw -B verify
```

Expected: the build passes with no warnings, and the new tests,
`ApplicationTests` and `ArchitectureTest` pass.

If the application context fails to start with an unsatisfied
dependency on a port, a use case was registered before its port had an
adapter: see [java/use-case-wiring.md](java/use-case-wiring.md).

## Without Python

Only reading the manifest uses Python; follow [manifest.md](manifest.md)
to read it by hand.
