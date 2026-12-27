# Generating tests in a Java project

Which kind of test each class gets, by where it lives, and what each
kind looks like with JUnit, AssertJ, Spring Boot's test slices and
Testcontainers. Package layouts are in
[java/layouts.md](java/layouts.md).

`<base package>` is `project.base-package` from the manifest. The
examples test the code of a `Coupon`.

Built: a service test on `layered`, handler tests on `vertical-slice`,
and a use case test in a hexagonal module.

**Not built yet:** the other kinds of test written through this skill
(model, adapters, web, broker, jobs). Their shapes are those of the
tests the examples already pass with.

**Event sourcing:** not built yet. Tests of event-sourced aggregates and
of sagas follow the `add-event-sourcing` and `add-saga` references.

## Before you start

Run the build, make sure it passes, and note the number of tests it
reports and how many lines of its output contain `WARN`:

```bash
./mvnw -B verify
```

A class `X` is considered untested when no `XTest` exists in the same
package of `src/test/java` and no other test exercises it. A test that
only declares it as a mock does not exercise it. A slow integration test
that passes through it covers its main path, not its refusals: list the
class and say what is already covered.

## 1. Which test for which class

Find the class's package in the table of the project's base. In a
`modular-monolith`, use the table of the module's base, with
`<base package>.<module>` as the root.

### `hexagonal`

Roles are those of [java/layouts.md](java/layouts.md); their package
names depend on the manifest's `naming`.

| Class is in | Kind | Section |
|---|---|---|
| Domain | Unit test | 2 |
| Use cases | Unit test with in-memory fakes of the outbound ports | 3 |
| `<outbound adapters>.persistence` | Integration test against PostgreSQL, through the port | 4 |
| `<inbound adapters>.rest` | Web test with the inbound ports mocked | 5 |
| `<inbound adapters>.messaging` | Integration test that sends a message to the broker | 6 |
| `<outbound adapters>.messaging` | Integration test that reads the broker | 6 |
| `<inbound adapters>.scheduling` | Unit test of the job with the port mocked | 7 |
| Ports, configuration | None of their own | — |

### `layered`

| Class is in | Kind | Section |
|---|---|---|
| `model` | Unit test | 2 |
| `service` | Test of the service against PostgreSQL | 4 |
| `repository` | Integration test against PostgreSQL, only for a repository with declared query methods or one whose entity has no mapping test yet | 4 |
| `controller` | Web test with the service mocked | 5 |
| `messaging` | Integration test with the broker | 6 |
| `dto`, `config`, `exception` | None of their own | — |

### `vertical-slice`

| Class | Kind | Section |
|---|---|---|
| Model class in `shared.<concept>` or in a feature | Unit test, and a mapping test against PostgreSQL | 2, 4 |
| `<Feature>Handler` | Test of the handler against PostgreSQL | 4 |
| `<Feature>Endpoint` | Web test with the handler mocked | 5 |
| `<Feature>Listener` | Integration test that sends a message to the broker | 6 |
| `<Feature>Job` | Unit test of the job with the handler mocked | 7 |
| Records, `shared.config`, `shared.web`, `shared.api` | None of their own: the error handler is covered by the web tests | — |

### `modular-monolith`

Each class by its module's base, above. A flow that crosses modules
(a call through a module's public interface, or a public event and its
listener) gets one integration test in the base package of the test
sources: a `@SpringBootTest` that acts on the first module and waits for
the effect in the second with Awaitility, because module listeners run
after the commit on another thread. `ModularityTest` already checks the
module boundaries.

## 2. Unit tests of the model

Plain JUnit and AssertJ; no Spring, no mocks, no clock.

```java
package <package of the class>;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class CouponTest {

    private static final Instant NOW = Instant.parse("2026-01-10T10:00:00Z");
    private static final Instant NEXT_WEEK = NOW.plus(Duration.ofDays(7));

    @Test
    void aRedeemedCouponCannotBeRedeemedAgain() {
        var coupon = Coupon.issue(CouponId.newId(), "WELCOME", new Discount(10), NEXT_WEEK, NOW);
        coupon.redeem(NOW);

        assertThatThrownBy(() -> coupon.redeem(NOW)).isInstanceOf(CouponAlreadyRedeemedException.class);
    }
}
```

What to cover, reading the class top to bottom:

- every way of creating it: one valid case, and one test per condition
  that refuses;
- every operation: the state after it, and one test per refusal;
- every boundary in a condition, on both sides (`<` against `<=`: the
  value just inside and the value just outside);
- derived values (`total`, `available`) with numbers that would expose a
  wrong formula;
- events the object records, if it does: which one, with what, and that
  restoring from stored state records none.

Value objects with a rule get their own test class. Build objects only
through public constructors and factories, as any caller would.

## 3. Unit tests of use cases (`hexagonal`)

No Spring and no mocks: the use case is built with `new`, with in-memory
fakes of its outbound ports and a fixed clock.

```java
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

**Fakes** live in the test package that is the parent of the ports and
use cases (`application` for `ports-and-adapters`, `usecase` for
`clean`, `core.application` for `onion`), are public, and are shared by
all use case tests. Reuse the ones that exist. A missing one is written
once:

- a repository port: a `LinkedHashMap` keyed by id, with every finder
  filtering by the condition its name states. It stores and returns
  copies, made with the model's `restore`, when that takes its state;
- a port that sends something out: a list of what it was given, with an
  accessor;
- a port with a single method that returns a value: a lambda in the
  test is enough.

Cover: the successful path, asserting what the fakes hold afterwards;
"not found"; each refusal the use case adds itself; what was handed to
each sending port. Do not repeat the aggregate's rules here.

## 4. Tests against PostgreSQL

All of them import `DatabaseConfiguration`, the class in the base package
of the test sources that gives them a database, and run in a transaction
that is rolled back after each test. If the project does not have that
class, they import `TestcontainersConfiguration`, from the same package,
like its other tests.

**A persistence adapter (`hexagonal`)**, through its port:

```java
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
        var coupon = Coupon.issue(CouponId.newId(), "WELCOME", new Discount(10), NOW.plus(Duration.ofDays(7)), NOW);

        coupons.save(coupon);
        entityManager.flush();
        entityManager.clear();

        assertThat(coupons.findById(coupon.id())).get().usingRecursiveComparison().isEqualTo(coupon);
    }
}
```

After every `save` whose result the test reads back, call
`entityManager.flush()` and `entityManager.clear()`, as above, also
before a finder and between the two saves of an update. Without them
`findById` hands back the entity the adapter has just saved, no row is
written or read, and the test passes whatever the mapping says. If the
existing class has tests that read back without them, add the calls to
those tests too and say so.

Cover: store and restore with every field set to a value other than its
default; saving again after a change; each finder, with rows that match
and rows that must not; an id that does not exist. If the aggregate
collects events in a field, add `.ignoringFields("<field>")`. Read
adapters of the same package (`…ViewsAdapter`) are added to the same
`@Import` and covered in the same class.

**A service (`layered`) or a handler (`vertical-slice`)**, with the real
repository:

```java
@DataJpaTest
@Import({DatabaseConfiguration.class, CouponService.class, CouponServiceTest.FixedClock.class})
class CouponServiceTest {

    private static final Instant NOW = Instant.now().truncatedTo(ChronoUnit.MICROS);

    @Autowired
    CouponService service;

    @Autowired
    CouponRepository coupons;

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

Import the class under test and nothing else of the application. Each
other constructor dependency that is not a repository is a
`@MockitoBean` (a publisher of events, a client) or, for a `Clock`, the
nested configuration above. Cover each public method: its effect read
back through the repository (after `entityManager.flush()` and
`clear()` on an injected `TestEntityManager`, when the method returns
nothing to assert on), "not found", and each refusal the class adds
itself. One test that a refusal of the model reaches the caller is
enough; do not repeat the model's rules.

**A mapping (`layered`, `vertical-slice`)**:

```java
@DataJpaTest
@Import(DatabaseConfiguration.class)
class CouponRepositoryTest {

    @Autowired
    CouponRepository coupons;

    @Autowired
    TestEntityManager entityManager;

    @Test
    void storesAndLoadsACoupon() {
        var coupon = …;
        coupons.saveAndFlush(coupon);
        entityManager.clear();

        assertThat(coupons.findById(coupon.getId())).get().satisfies(loaded -> { … });
    }
}
```

Assert every mapped field except the version, collections included.
Clearing the entity manager makes the test read the row back.

Imports: `DataJpaTest` is in
`org.springframework.boot.data.jpa.test.autoconfigure`,
`TestEntityManager` in `org.springframework.boot.jpa.test.autoconfigure`,
`TestConfiguration` in `org.springframework.boot.test.context`,
`MockitoBean` in `org.springframework.test.context.bean.override.mockito`.
PostgreSQL keeps instants to the microsecond: truncate test instants
with `truncatedTo(ChronoUnit.MICROS)`.

## 5. Web tests

One per controller or endpoint, with what it calls replaced by mocks.
They cover the HTTP mapping only.

```java
@WebMvcTest(CouponController.class)
class CouponControllerTest {

    @Autowired
    MockMvcTester mvc;

    @MockitoBean
    RedeemCouponUseCase redeemCoupon;

    @Test
    void answersConflictWhenTheCouponWasAlreadyRedeemed() {
        var id = new CouponId(UUID.randomUUID());
        willThrow(new CouponAlreadyRedeemedException(id)).given(redeemCoupon).redeem(new RedeemCouponCommand(id));

        assertThat(mvc.post().uri("/coupons/{id}/redemption", id.value()))
                .hasStatus(HttpStatus.CONFLICT)
                .hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
    }
}
```

Declare a `@MockitoBean` for **every** constructor parameter of the
class under test, or the test context does not start. Read the
operations and their statuses from the OpenAPI contract
(`src/main/resources/openapi.yaml`, or `openapi/<module>.yaml`) and
cover, per operation: the success status with one field of the body (and
the `Location` header of a creation); every error status the contract
lists, checking `application/problem+json`; and, if it has a body, an
invalid body answered with `400`. A `400` that only a malformed id can
cause needs no test: Spring answers it.

`WebMvcTest` is in `org.springframework.boot.webmvc.test.autoconfigure`,
`MockMvcTester` in `org.springframework.test.web.servlet.assertj`,
`given` and `willThrow` in `org.mockito.BDDMockito`. A method that
returns is stubbed with `given(mock.method(…)).willReturn(…)` or
`.willThrow(…)`; a void one with `willThrow(…).given(mock).method(…)`.

### With `auth`

**Not built yet** through this skill; the listing is the one the `auth`
add-on's web tests use.

The API is behind the security configuration of the `auth` add-on, and
a slice test does not load it by itself: import it and give every
request a token.

```java
@WebMvcTest(CouponController.class)
@Import(SecurityConfiguration.class)
class CouponControllerTest {

    @Test
    void answersConflictWhenTheCouponWasAlreadyRedeemed() {
        …
        assertThat(mvc.post().uri("/coupons/{id}/redemption", id.value()).with(jwt()))
                .hasStatus(HttpStatus.CONFLICT);
    }
}
```

`jwt()` comes from
`org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors`;
`SecurityConfiguration` is in the configuration package (or
`shared.security`). An operation with `@PreAuthorize` gets
`jwt().authorities(new SimpleGrantedAuthority("ROLE_<role>"))`, and one
more test with a plain `jwt()` answered `403`. Cover also one request
without a token answered `401`. An operation that reads who is calling
(`Caller.id()`) needs a UUID as the subject,
`jwt().jwt(token -> token.subject(CALLER.toString()))`, and answers `401`
to a plain `jwt()`. An operation open to everybody (`permitAll` in
`SecurityConfiguration`, `security: []` in the contract) is called without
a token and has no `401` test here. A test that fails with `403` on a `POST`
without a role check lacks the `@Import`: the default security of the
slice is checking CSRF.

## 6. Tests with the broker

`@SpringBootTest` with `TestcontainersConfiguration`, in the base
package of the test sources. If the project already has a
`…ConsumingIntegrationTest` or `…PublishingIntegrationTest` for the same
source or aggregate, add test methods to it and reuse its helpers;
these tests are slow to start and one class per direction is enough.

**A listener.** Send the message as the publisher would (the full
envelope as JSON, with the publisher's whole payload), then wait for the
effect with Awaitility and assert it in the database or through a port:

```java
await().atMost(Duration.ofSeconds(30)).untilAsserted(() -> assertThat(…).isEqualTo(…));
```

Cover: the effect of each handled event type; the same event id sent
twice having its effect once (the second time with other data, about
another thing or with another value, so that a use case idempotent by
itself does not hide a missing inbox; then send a third event with
another id and wait for its effect before asserting); an unreadable
message arriving at the dead-letter destination.
With Kafka send with `KafkaTemplate.send(topic, key, body)`; with
RabbitMQ with `RabbitTemplate.send(exchange, routingKey, message)`,
where the routing key is the event type.

**A publisher.** Perform the operation through its use case, service or
handler, then read the broker: with Kafka, a consumer from
`ConsumerFactory.createConsumer("<a group no other test uses>", null)`
subscribed to the topic, polled inside `await()`, filtering records by
key; with RabbitMQ, a durable queue declared in the test and bound to
the exchange with `#`, read with `RabbitTemplate.receive(queue, 500)`.
Assert the envelope: `type`, `source`, `subject`, and the payload fields.
With Kafka the consumer must read from the start of the topic: pass
`Properties` with `auto.offset.reset` as `earliest` to it
(`createConsumer(group, null, null, properties)`). As a property of
`@SpringBootTest` it would start one more application context, with its
own broker.

Never create `src/test/resources/application.yaml`: it replaces the main
one in every test. Put those that every test needs in
`src/test/resources/config/application.yaml`, which is added to the main
one; a property on a test class starts one more application context.

## 7. Jobs

A job only triggers a use case, so its test builds it with `new` and a
mock of what it calls, invokes the scheduled method directly, and
verifies the call (`then(port).should().method(…)`, from
`org.mockito.BDDMockito`, with `Mockito.mock(…)`). Scheduling and
locking are the framework's and are not tested. A job that calls the
use case once for each of many things gets the case in which one fails
and the others are still done. Follow the job test that exists in the
project, if there is one.

## 8. What not to write

- A test of a getter, a record without rules, or a constructor that
  only assigns.
- A test that repeats the implementation (asserting that a mock was
  called with the arguments the code obviously passes) where a result
  can be asserted instead.
- A second test of a rule already covered one layer down: the web test
  does not re-test the use case, the use case test does not re-test the
  aggregate.
- A `@SpringBootTest` for something a slice or a plain unit test
  covers.
- A test that asserts behaviour you believe is wrong. Report it.

## 9. Build

```bash
./mvnw -B verify
```

Expected: the build passes with no new `WARN` lines, and the number of
tests grew by the number written. Check that each new class appears in
the output (`Tests run: …, in <class>`): a test class whose name does
not end in `Test` or `Tests` is silently not run.

## Without Python

Only reading the manifest uses Python; follow [manifest.md](manifest.md)
to read it by hand.
