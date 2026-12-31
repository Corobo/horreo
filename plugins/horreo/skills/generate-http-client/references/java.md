# Calling another service from a Java project

One operation of another system, called with Spring's `RestClient`.
Package layouts are in [java/layouts.md](java/layouts.md) and versions in
[java/versions.md](java/versions.md): declare Spring Boot managed
dependencies without a version. The reasoning is in horreo's ADR 0032.

`<base package>` is `project.base-package` from the manifest. In the
examples, `coupons-service` asks `loyalty`, another service, which
discount a customer has as a member, and grants a coupon with it.

What this skill writes on each base:

| Base | What the project asks for | Who calls | Exceptions |
|---|---|---|---|
| `hexagonal` | An outbound port | `<System>HttpAdapter` in `<outbound adapters>.http` | The domain |
| `layered` | The public methods of the client | `<System>Client` in `client` | `exception` |
| `vertical-slice` | The methods of the client | `<System>Client` in the feature, or in `shared.<system>` once a second feature calls that system | Next to the client |
| `modular-monolith` | As the module's base says, inside the module package | As the module's base says | As the module's base says |

Built, each with `./mvnw -B verify`: a read, its tests, the
architecture rules and the use case of section 6 with its test, in
`hexagonal` with `cqrs`, `layered`, `vertical-slice` and a hexagonal
module of a `modular-monolith` with `observability`, where the test of
section 8 was built too; the client alone, without a use case, in
`hexagonal` with the `clean` naming and in a project without `rest-api`
or a web server; a use case that existed before, in `hexagonal` and
`layered`; a call that changes something, a 409 with an exception of its
own, an optional parameter and the `409`, `502` and `503` of the
project's own API, in `layered`; the fake of the port, in `hexagonal`; a
fixed key, in `vertical-slice`; a contract read from an OpenAPI document,
in `layered`. The test of section 6 was seen to fail with the
transaction around the call on the first three, and the architecture
rules with a class that breaks each one. The token of the caller
(section 9) was built in `hexagonal` with `persistence`, with a use case
that existed before, and in `vertical-slice` with and without it, each
with a real token of Keycloak that reaches the stub and, where there was
`persistence`, with the audience check of `add-auth`. Its tests were seen
to fail without the header, with the token read inside `call` and with
the token in a message, and the rule of `add-auth` with Spring Security in the
client. A second operation of the same system, which does not send the
token, was built in `hexagonal` next to one that does.

**Not built yet:** the `onion` naming; modules whose base is `layered` or
`vertical-slice`; `hexagonal` and `layered` without `persistence`;
`layered` and `vertical-slice` without `rest-api`; the token of the caller
in `layered` and in a `modular-monolith`; a second operation on the other
bases, or one that sends the token too; a second system, or a second
module that calls the same one; a port only a query uses, with `cqrs`;
a field that may be absent; moving a client to `shared.<system>`; the line of `compose.yaml`; `add-rest-api` applied
after a client, or `add-persistence` on another base than `hexagonal`.

**Not written by this skill:** OAuth 2.0 credentials of the service
itself.

## Before you start

Run the build, make sure it passes, and note how many lines of its
output contain `WARN`, to compare at the end:

```bash
./mvnw -B verify
```

Then look for a client the project already has (`RestClient`,
`RestTemplate`, `@HttpExchange`). A second operation of the same system
is a method added to its class and, in `hexagonal`, to its port and to
the fake of the port, with an answer record and tests of its own. If the
project calls other systems in another way, tell the user and let them
choose which way to follow. If
`layered` already has a `client` package with something else in it
(customers, for example), or `vertical-slice` has other classes whose
name ends in `Client`, ask for another name for these.

## 1. Conventions for every base

**Listings.** The listings below leave out the imports of the project's
own classes; add them. They are written for `hexagonal`; sections 2 to 5
say what changes on each base.

**Three failures, and only two exceptions.** Whoever calls has to tell
these apart, and needs to know nothing about HTTP to do it:

| What happened | What the caller gets |
|---|---|
| The thing asked for does not exist (404 on a read) | An empty `Optional` |
| The system answered no: any other 4xx | `<System>RefusedException`. The same request gets the same answer |
| No usable answer: no connection, no answer in time, 5xx, 408, 429, a redirect, an answer that cannot be read or lacks a field | `<System>UnavailableException`. Another attempt may work |

A status to which the contract gives a meaning the use case decides on (a
409 for "already redeemed") gets a result or an exception of its own,
named after the meaning and checked before `checkStatus`, as the 404 is
below. Add such an exception to the first `catch` of `call`: without it,
it leaves as unavailable. A 404 on a call that changes something is a refusal, unless the
user says otherwise.

```java
package <domain>;

/**
 * Raised when the loyalty service gave no usable answer: it could not be reached, took too long, failed or sent
 * something unreadable.
 */
public class LoyaltyUnavailableException extends RuntimeException {

    public LoyaltyUnavailableException(String message) {
        super(message);
    }

    public LoyaltyUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
```

`LoyaltyRefusedException` is the same with only the first constructor:
"Raised when the loyalty service refused a request. Asking again gives
the same answer." The messages carry the status and nothing of the
answer, which may hold personal data. The cause of an answer that cannot
be read is the exception of Jackson, and its message can quote part of
that answer: whoever logs the cause logs that part too.

**The dependency.** Add to `pom.xml`, unless it is there:

```xml
<dependency>
  <groupId>org.springframework.boot</groupId>
  <artifactId>spring-boot-starter-restclient</artifactId>
</dependency>
```

It brings `RestClient`, its auto-configured builder and Jackson, and no
web server. The web starter alone does not bring the builder.

**The configuration.** Add to `src/main/resources/application.yaml`, one
entry per system:

```yaml
clients:
  loyalty:
    base-url: ${LOYALTY_URL:http://localhost:8081}
    connect-timeout: PT2S
    timeout: PT5S
```

The default address is for local work; each environment sets
`LOYALTY_URL`. If the contract's `servers` have a path (`/api/v1`), it is
part of the address.

**The class that calls:**

```java
package <outbound adapters>.http;

import java.io.IOException;
import java.time.Duration;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.http.client.ClientHttpRequestFactoryBuilder;
import org.springframework.boot.http.client.HttpClientSettings;
import org.springframework.boot.http.client.HttpRedirects;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.ClientHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.json.JsonMapper;

/**
 * Asks the loyalty service over HTTP. Whatever goes wrong leaves as refused or as unavailable.
 */
@Component
class LoyaltyHttpAdapter implements Memberships {

    private static final int MAX_ANSWER_BYTES = 1_000_000;

    private final RestClient client;
    private final JsonMapper json;

    LoyaltyHttpAdapter(RestClient.Builder builder, JsonMapper json,
            @Value("${clients.loyalty.base-url}") String baseUrl,
            @Value("${clients.loyalty.connect-timeout:PT2S}") Duration connectTimeout,
            @Value("${clients.loyalty.timeout:PT5S}") Duration timeout) {
        // With the JDK client the read timeout limits the whole answer. With others it may limit only each read.
        var requests = ClientHttpRequestFactoryBuilder.jdk().build(HttpClientSettings.defaults()
                .withTimeouts(connectTimeout, timeout).withRedirects(HttpRedirects.DONT_FOLLOW));
        this.client = builder.baseUrl(baseUrl).requestFactory(requests).build();
        this.json = json;
    }

    @Override
    public Optional<Membership> findByCustomer(UUID customerId) {
        return call(() -> client.get().uri("/members/{customerId}", customerId).accept(MediaType.APPLICATION_JSON)
                .exchange((request, response) -> {
                    if (response.getStatusCode().isSameCodeAs(HttpStatus.NOT_FOUND)) {
                        return Optional.empty();
                    }
                    checkStatus(response);
                    var answer = read(response, MemberAnswer.class);
                    return Optional.of(new Membership(customerId, new Discount(answer.percentOff())));
                }));
    }

    private static <T> T call(Supplier<T> request) {
        try {
            return request.get();
        } catch (LoyaltyRefusedException | LoyaltyUnavailableException e) {
            throw e;
        } catch (RuntimeException e) {
            throw new LoyaltyUnavailableException("The loyalty service gave no usable answer", e);
        }
    }

    private static void checkStatus(ClientHttpResponse response) throws IOException {
        var status = response.getStatusCode();
        if (status.is2xxSuccessful()) {
            return;
        }
        if (status.is4xxClientError() && !status.isSameCodeAs(HttpStatus.REQUEST_TIMEOUT)
                && !status.isSameCodeAs(HttpStatus.TOO_MANY_REQUESTS)) {
            throw new LoyaltyRefusedException("The loyalty service refused the request with " + status.value());
        }
        throw new LoyaltyUnavailableException("The loyalty service answered " + status.value());
    }

    private <T> T read(ClientHttpResponse response, Class<T> type) throws IOException {
        // Closing the body here stops the download of a longer answer, which Spring would read to its end.
        try (var body = response.getBody()) {
            return json.readValue(body.readNBytes(MAX_ANSWER_BYTES), type);
        }
    }
}
```

- **Take the injected `RestClient.Builder`.** It is a new one for each
  class, and it carries the tracing. `RestClient.create()` does not.
- **`exchange` and not `retrieve`**, so that this class decides what each
  status means and how much it reads. The status handlers of
  `RestClient` are not applied with it.
- **`call` is around everything**, the mapping included: a value object
  that refuses what the other system sent would otherwise leave as an
  `InvalidValueException`, which the project's own API answers with a
  400, blaming its caller.
- Values go in the template (`/members/{customerId}`,
  `?country={country}`), never joined to the string: the template
  encodes them, except `..`, `.` and an empty value, which change the
  path. If a free text goes there, refuse those three before the call.
  The template is also the `uri` tag of the metrics of the client: with
  the values joined to the string each address is a new one, and after a
  hundred Spring Boot stops measuring the addresses that come later, with
  one `WARN`. With `uri(address -> …)`, below, the tag is `none`.
  A parameter that may be absent takes the builder, `uri(address -> …)`,
  with `path`, `queryParamIfPresent("country", country)` and
  `build(customerId)`.
- `timeout` runs from the request until the whole answer has been read. A
  host that does not accept the connection is given up earlier, after
  `connect-timeout`.

**The answer** is a package-private record with only the fields the
project needs, named and typed as in the contract. Jackson ignores the
rest, so the other system may add fields:

```java
/**
 * The fields this service reads of a member.
 */
record MemberAnswer(Integer percentOff) {

    MemberAnswer {
        Objects.requireNonNull(percentOff, "percentOff");
    }
}
```

`requireNonNull` is what notices a field that is missing, renamed or
null: the call ends as unavailable, with a cause that names the field.
That cause reaches the log only if nobody handles the exception, or
whoever does logs it: with `rest-api` the exception is answered with a
503 and nothing is logged at the default levels. Use the wrapper types (`Integer`, `Boolean`), which can be null,
and `BigDecimal` for a `number` of the contract: Jackson reads 15.7 into
an `Integer` as 15, without an error.
When the contract is an OpenAPI document, look at the `required` list of
the schema. A field that is not in it may be absent in a correct answer:
ask the user what the project does then, and leave it out of the checks.
Nothing compares the record with the document in the build: if the
document changes, the first sign is the exception above.

**A call that changes something:**

```java
@Override
public void redeemPoints(UUID redemptionId, UUID customerId, int points) {
    call(() -> client.post().uri("/members/{customerId}/redemptions", customerId)
            .header("Idempotency-Key", redemptionId.toString())
            .contentType(MediaType.APPLICATION_JSON).body(new RedemptionRequest(points))
            .exchange((request, response) -> {
                checkStatus(response);
                return null;
            }));
}
```

Here `LoyaltyUnavailableException` means **not known**: the other system
may have done it before the answer was lost. Say so in the comment of
the method. The header, or whatever the contract calls it, exists only if
the contract has it. Its value identifies what is being done and comes
from the caller, so that a second attempt carries the same one.

**Attempts.** The class makes one, and adds no retry. Tell the user when
a caller may repeat a call:

- after unavailable, a read, or a change the contract declares
  idempotent (a `PUT` or a `DELETE` that says so, or a key as above);
- never after refused, and never another change: it could be done twice.

There is one repetition that nobody asks for. When a connection is cut
before any answer, the JDK's client sends a **GET** or a **HEAD** once
more by itself, and has no setting against it. A `POST`, `PUT`, `PATCH`
or `DELETE` is sent once. Both attempts share the timeout.
It is harmless because a GET changes nothing; if the contract has a GET
that does, tell the user that it can arrive twice.

**A fixed key.** When the other system asks for one, add
`api-key: ${LOYALTY_API_KEY:}` to the entry in `application.yaml`, a
constructor parameter `@Value("${clients.loyalty.api-key}") String apiKey`
and `.defaultHeader("X-Api-Key", apiKey)` (the header of the contract) to
the builder. Without the variable the other system refuses the call.

**The token of the caller.** When the other system expects it, section 9
says what to check first and what changes here.

**Errors of the project's own API.** Only with `rest-api`, and only when
an operation already reaches the call: add to the operation, in the
contract, a `503` for unavailable and a `502` for refused (components
`ServiceUnavailable` and `BadGateway`; with `auth` the first one is
there, on every operation: keep it), and a method for each to the class
that maps the exceptions, like the ones it has. Unmapped, both are
a `500`. When it is the project that refuses because of the answer
(`NotAMemberException`), that is a broken business rule: `409`. When
there is no such operation yet, say this in the summary:
`generate-endpoint` maps the exceptions of the use case it exposes.

**Compose.** Inside a container `localhost` is the container itself. If
`compose.yaml` has the application's service, add `LOYALTY_URL` to its
`environment`, with the address the user gives. In a project inside a
larger repository, give the line for the file at the root instead.

## 2. Base `hexagonal`

Package names depend on the manifest's `naming`; use the table in
[java/layouts.md](java/layouts.md).

| Piece | Where |
|---|---|
| Port, `Memberships` | `<outbound ports>` |
| Result, `Membership`, and the two exceptions | `<domain>` |
| `LoyaltyHttpAdapter`, `MemberAnswer` | `<outbound adapters>.http` |

The port is named after what the project looks for and not after the
system or HTTP. With `cqrs`, a port that only a query uses goes in
`<outbound ports>.query` and returns a view or JDK types, as that add-on
says; any other goes in `<outbound ports>`.

```java
package <outbound ports>;

import java.util.Optional;
import java.util.UUID;

/**
 * The members of the loyalty programme, which another service owns.
 */
public interface Memberships {

    /**
     * The membership of the customer, or empty if there is none. Raises {@link LoyaltyUnavailableException} when
     * there is no usable answer and {@link LoyaltyRefusedException} when the question is refused.
     */
    Optional<Membership> findByCustomer(UUID customerId);
}
```

The fake of the port, `InMemoryMemberships`, goes with the other fakes
of the project when a use case needs it: a map, and a method that makes
it raise `LoyaltyUnavailableException`.

### Architecture rules for `hexagonal`

Add to `ArchitectureTest` the constant, the two static imports and the
rule:

```java
import static com.tngtech.archunit.base.DescribedPredicate.not;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAPackage;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAnyPackage;
```

```java
private static final String HTTP_CLIENTS = "<outbound adapters>.http..";
```

```java
@ArchTest
static final ArchRule http_clients_use_only_the_client_of_spring_web =
        noClasses().that().resideInAPackage(HTTP_CLIENTS)
                .should().dependOnClassesThat(resideInAPackage("org.springframework.web..")
                        .and(not(resideInAnyPackage("org.springframework.web.client..",
                                "org.springframework.web.util.."))))
                .allowEmptyShould(true);
```

With `rest-api`, the project also has
`spring_web_is_only_used_by_the_rest_adapter`, which forbids
`org.springframework.web` to every adapter but that one. `RestClient` is
in `org.springframework.web.client`, so the build fails until the rule
knows the new package. The change is one word:

```diff
-            noClasses().that().resideOutsideOfPackages(REST_ADAPTER, CONFIG)
+            noClasses().that().resideOutsideOfPackages(REST_ADAPTER, HTTP_CLIENTS, CONFIG)
                     .should().dependOnClassesThat().resideInAPackage("org.springframework.web..")
```

Show it with the reason: the rule keeps HTTP out of the rest of the
service, and this package is where outbound HTTP belongs. What it gave
up there, the new rule takes back except for the client itself and the
builder of addresses (`org.springframework.web.util`). A
`RestClient` in a use case or in another adapter still breaks the build.

## 3. Base `layered`

| Piece | Where |
|---|---|
| `LoyaltyClient`, public with public methods; `MemberAnswer` | `<base package>.client`, a new package beside `repository`, with a `package-info.java` if the others have one |
| Result, `Membership` | `<base package>.model` |
| The two exceptions | `<base package>.exception` |

There is no interface: the class of section 1 without `implements` and
`@Override`. Only services call it. A test of a service replaces it with
`@MockitoBean`.

### Architecture rules for `layered`

The static imports and `http_clients_use_only_the_client_of_spring_web`
of section 2, with this constant, and one more rule. Add the constants
the class lacks:

```java
private static final String HTTP_CLIENTS = "<base package>.client..";
```

```java
@ArchTest
static final ArchRule http_clients_are_only_used_by_services =
        noClasses().that().resideOutsideOfPackages(SERVICE, HTTP_CLIENTS, CONFIG)
                .should().dependOnClassesThat().resideInAPackage(HTTP_CLIENTS)
                .allowEmptyShould(true);

@ArchTest
static final ArchRule http_clients_do_not_depend_on_the_layers =
        noClasses().that().resideInAPackage(HTTP_CLIENTS)
                .should().dependOnClassesThat().resideInAnyPackage(CONTROLLER, SERVICE, REPOSITORY, DTO)
                .allowEmptyShould(true);
```

With `rest-api`, `spring_web_is_only_used_by_the_controllers` changes as
in section 2: `resideOutsideOfPackages(CONTROLLER, HTTP_CLIENTS, CONFIG)`.

## 4. Base `vertical-slice`

Everything is package-private in the feature that needs the answer:
`LoyaltyClient` (the class of section 1 without `implements` and
`@Override`), `MemberAnswer`, `Membership` and the two exceptions. The
classes are named after the system and not after the feature, so that
nothing is renamed when a second feature calls the same system: then the
client, its result and its exceptions move to `shared.loyalty` and become
public. Show the move as a diff.

An exception that stays in the feature is mapped in its endpoint; one in
`shared`, in `ProblemDetailsHandler`.

### Architecture rules for `vertical-slice`

The static imports of section 2, and:

```java
@ArchTest
static final ArchRule http_clients_use_only_the_client_of_spring_web =
        noClasses().that().haveSimpleNameEndingWith("Client")
                .should().dependOnClassesThat(resideInAPackage("org.springframework.web..")
                        .and(not(resideInAnyPackage("org.springframework.web.client..",
                                "org.springframework.web.util.."))))
                .allowEmptyShould(true);
```

With `rest-api`, `spring_web_is_only_used_by_endpoints` lets the clients
through by name, as it does with the endpoints:

```diff
-            noClasses().that().resideOutsideOfPackages(HTTP_API, WEB).and().haveSimpleNameNotEndingWith("Endpoint")
+            noClasses().that().resideOutsideOfPackages(HTTP_API, WEB).and().haveSimpleNameNotEndingWith("Endpoint")
+                    .and().haveSimpleNameNotEndingWith("Client")
```

## 5. Base `modular-monolith`

Ask which module makes the call, read its `base` in the manifest's
`[[modules]]` and follow section 2, 3 or 4 with `<base package>.<module>`
in place of `<base package>`. The differences:

- **The rule** goes in the `ArchitectureTest` of that module. The other
  modules keep theirs.
- **The entry in `application.yaml`** belongs to the application. A
  second module that calls the same system has its own client and
  exceptions, in its own words, and reads the same entry.
- `UseCaseTransactions` is the public class of `shared.transaction`, and
  `@Bean` method names are global: see
  [java/use-case-wiring.md](java/use-case-wiring.md).

## 6. Calling it without a transaction

A transaction holds a connection of the pool from its first query to its
end. With the call inside, every request waits for the other system with
a connection in its hand, and when that system is slow the pool runs out
for the whole service. So the call comes first, without a transaction,
and what it found is stored in one of its own.

**`hexagonal`.** Two use cases. The one that calls takes the port and the
inbound port of the one that stores, and decides nothing the domain
should:

```java
@Override
public CouponId grant(GrantMemberCouponCommand command) {
    var membership = memberships.findByCustomer(command.customerId())
            .orElseThrow(() -> new NotAMemberException(command.customerId()));
    return issueCoupon.issue(new IssueCouponCommand(command.code(), membership.discount(), command.expiresAt()));
}
```

It is registered **as it is**, without `UseCaseTransactions`; the bean it
receives already has its transaction:

```java
@Bean
GrantMemberCouponUseCase grantMemberCouponUseCase(Memberships memberships, IssueCouponUseCase issueCoupon) {
    // No transaction here: it would hold a connection while the loyalty service answers.
    return new GrantMemberCouponService(memberships, issueCoupon);
}
```

The rest of the wiring is in
[java/use-case-wiring.md](java/use-case-wiring.md).

**When the use case exists already**, which is the usual request, it keeps
its port, its callers and its name, and becomes the one that calls. Its
old body moves to a new use case with a port of its own
(`StoreOrderUseCase` for `PlaceOrderUseCase`), which keeps the
transaction and takes the old unit test with it. The old one gets a new
unit test, with a fake of the port, and loses `UseCaseTransactions`.

**`layered` and `vertical-slice`.** The method that calls has no
`@Transactional`, and stores through a `TransactionTemplate`, which
Spring Boot provides:

```java
public Coupon grant(UUID customerId, String code, Instant expiresAt) {
    var membership = loyalty.findByCustomer(customerId).orElseThrow(() -> new NotAMemberException(customerId));
    return transactions.execute(status -> coupons.save(
            new Coupon(UUID.randomUUID(), code, membership.discount(), expiresAt, clock.instant())));
}
```

`TransactionTemplate` is in `org.springframework.transaction.support`. Do
not move the second half to a `@Transactional` method of the same class:
a call from inside the class does not pass through Spring, and runs
without a transaction. In a method that exists already, `@Transactional`
goes and the old body goes inside the `TransactionTemplate`.

On every base:

- What the second half needs from the database it loads itself, and it
  checks the rules again: time has passed since the call.
- If the call needs something stored, read it before in a short
  transaction of its own, and pass on plain values and not the entity.
- **When the caller has a transaction already**, the split is lost. The
  listener of a broker does: it records the event and does the work in
  one. Do not put the call there. Let the listener store that the work
  is pending, and a job (`add-scheduled-jobs`) make the call. Neither has
  a caller, so a call with the token of the caller cannot be made this
  way (section 9).
- If the other system must be told of a change that is stored, there is
  no order without a gap: stored and not told, or told and not stored.
  If that matters, it is an event (`generate-domain-event`).

**The tests that start the whole application** and reach a use case that
now calls would call the default address. Look for them
(`@SpringBootTest`) and give each a `@MockitoBean` of the port or of the
client, with its answer, or point `clients.loyalty.base-url` at a stub.

**Test**, only with `persistence`, in the base package of the test
sources. The pool has one connection, and the stub asks for it in the
middle of the call:

```java
@SpringBootTest(properties = {
        "spring.datasource.hikari.maximum-pool-size=1", "spring.datasource.hikari.connection-timeout=2000"})
@Import(TestcontainersConfiguration.class)
class GrantMemberCouponConnectionIntegrationTest {

    private static HttpServer loyalty;

    @Autowired
    DataSource dataSource;

    @Autowired
    GrantMemberCouponUseCase grantCoupon;

    @DynamicPropertySource
    static void loyaltyService(DynamicPropertyRegistry registry) throws IOException {
        loyalty = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        loyalty.start();
        registry.add("clients.loyalty.base-url", () -> "http://localhost:" + loyalty.getAddress().getPort());
    }

    @AfterAll
    static void stop() {
        loyalty.stop(0);
    }

    @Test
    void holdsNoConnectionWhileTheLoyaltyServiceAnswers() {
        var connectionWasFree = new AtomicBoolean();
        loyalty.createContext("/members", exchange -> {
            try (var connection = dataSource.getConnection()) {
                connectionWasFree.set(connection.isValid(1));
            } catch (SQLException e) {
                connectionWasFree.set(false);
            }
            var body = "{\"percentOff\": 15}".getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });

        grantCoupon.grant(new GrantMemberCouponCommand(UUID.randomUUID(), "MEMBER-1", Instant.now().plusSeconds(3600)));

        assertThat(connectionWasFree).isTrue();
    }
}
```

On `vertical-slice`, where the handler is package-private, the test goes
in the feature's test package. In a `modular-monolith`, Spring Modulith
needs two connections to start: give the pool two and let the test hold
the second one, with
`try (var held = dataSource.getConnection()) { … }` around the call to
the use case.

The relay of the outbox, and any job that the tests do not stop, use the
same connection: give the ones that run often a long
delay in `properties`, for example `outbox.relay.fixed-delay=PT1H`.

## 7. Tests of the client

In the test package of the client, against `HttpServer` of the JDK: no
Spring context, no container and no new dependency. A mock of
`RestClient` would prove none of this.

```java
import com.sun.net.httpserver.HttpServer;

class LoyaltyHttpAdapterTest {

    private static final UUID CUSTOMER = UUID.randomUUID();

    private HttpServer loyalty;

    @BeforeEach
    void start() throws IOException {
        loyalty = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        loyalty.start();
    }

    @AfterEach
    void stop() {
        loyalty.stop(0);
    }

    @Test
    void findsTheMembershipOfACustomer() {
        answer("/members/" + CUSTOMER, 200, "{\"percentOff\": 15, \"since\": \"2024-01-01\"}");

        assertThat(client().findByCustomer(CUSTOMER)).contains(new Membership(CUSTOMER, new Discount(15)));
    }

    @Test
    void aCustomerWhoIsNotAMemberHasNoMembership() {
        answer("/members", 404, "");

        assertThat(client().findByCustomer(CUSTOMER)).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(ints = {400, 401, 403, 409, 422})
    void reportsARefusal(int status) {
        answer("/members", status, "");

        assertThatThrownBy(() -> client().findByCustomer(CUSTOMER)).isInstanceOf(LoyaltyRefusedException.class);
    }

    @ParameterizedTest
    @ValueSource(ints = {302, 408, 429, 500, 503})
    void reportsAFailureAndFollowsNoRedirect(int status) {
        answer("/members", status, "");
        answer("/moved", 200, "{\"percentOff\": 15}");

        assertThatThrownBy(() -> client().findByCustomer(CUSTOMER)).isInstanceOf(LoyaltyUnavailableException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "null", "<html>", "{}", "{\"percentOff\": null}", "{\"percentOff\": 900}"})
    void reportsAnAnswerItCannotUse(String body) {
        answer("/members", 200, body);

        assertThatThrownBy(() -> client().findByCustomer(CUSTOMER)).isInstanceOf(LoyaltyUnavailableException.class);
    }

    @Test
    void givesUpOnAnAnswerThatDoesNotEnd() {
        loyalty.createContext("/members", exchange -> {
            exchange.sendResponseHeaders(200, 100);
            exchange.getResponseBody().write("{\"percent".getBytes(StandardCharsets.UTF_8));
            exchange.getResponseBody().flush();
        });

        assertTimeoutPreemptively(Duration.ofSeconds(5), () -> assertThatThrownBy(
                () -> client().findByCustomer(CUSTOMER)).isInstanceOf(LoyaltyUnavailableException.class));
    }

    @Test
    void reportsThatNobodyAnswers() {
        var client = client();
        loyalty.stop(0);

        assertThatThrownBy(() -> client.findByCustomer(CUSTOMER)).isInstanceOf(LoyaltyUnavailableException.class);
    }

    private LoyaltyHttpAdapter client() {
        return new LoyaltyHttpAdapter(RestClient.builder(), JsonMapper.builder().build(),
                "http://localhost:" + loyalty.getAddress().getPort(), Duration.ofSeconds(1), Duration.ofSeconds(1));
    }

    private void answer(String path, int status, String body) {
        loyalty.createContext(path, exchange -> {
            var bytes = body.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Location", "/moved");
            exchange.sendResponseHeaders(status, bytes.length == 0 ? -1 : bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });
    }
}
```

- `assertTimeoutPreemptively` is JUnit's; `ParameterizedTest` and
  `ValueSource` come with the test starter.
- The good answer is the example of the contract, with the fields the
  project does not read. Each status the contract gives a meaning has its
  own test, which expects its own result or exception, instead of its
  number in a list.
- The last body is a value the domain refuses. Leave it out if every
  value of the type is good.
- For a call that sends something, keep what arrived in the stub
  (`exchange.getRequestMethod()`, `getRequestHeaders()`,
  `getRequestBody().readAllBytes()`) and check it.

## 8. Traces

With `observability`, there is nothing to configure: the injected builder
records a span of each call and sends the `traceparent` header, so the
other service continues the trace. It is one test, next to
`ObservabilityIntegrationTest` and with its annotations and its nested
`Spans` class. The stub is the one of section 6:

```java
@Test
void sendsTheTraceToTheLoyaltyService() {
    var received = new AtomicReference<String>();
    loyalty.createContext("/members", exchange -> {
        received.set(exchange.getRequestHeaders().getFirst("traceparent"));
        exchange.sendResponseHeaders(404, -1);
        exchange.close();
    });

    memberships.findByCustomer(UUID.randomUUID());

    await().atMost(Duration.ofSeconds(10)).untilAsserted(() -> assertThat(spans.getFinishedSpanItems())
            .anySatisfy(span -> assertThat(received.get()).contains(span.getTraceId(), span.getSpanId())));
}
```

The span carries the whole address of the call, values included: keep
personal data out of the path and the query when the contract leaves a
choice. When an answer cannot be read, the span also records the
exception of Jackson, whose message can quote part of that answer: if the
answers hold personal data, some of it can reach the traces that way.

## 9. The token of the caller

Only when the user said that the other system expects it, and only with
`auth`. The token that came with the request goes on as it is: it is not
exchanged, renewed or kept.

**Before writing anything:**

- **Everything that reaches the call is an HTTP operation that requires a
  token.** A listener and a job have none to forward, and an operation
  open to everybody (listed with `permitAll()` in `SecurityConfiguration`,
  with `security: []` in the contract) answers requests that send none. If
  one of them reaches it, say so and stop; for an open operation, offer
  to require a token on it. Do not store the token for later: it expires,
  and it is a credential.
- **The other system belongs to the same organisation** and trusts the
  same token issuer. Whoever receives the token can use it as the caller,
  on this API too. Outside the machine, its address is `https`.
- **The token must also name the other system in its `aud` claim.** This
  project accepts a token that carries its own `AUTH_AUDIENCE`, and a
  service secured the same way accepts only one that carries its own.
  With one of the two, the token is accepted here and refused there with
  a 401. In a real deployment the identity provider has to issue both; in
  Keycloak, one *Audience* mapper for each service. The realm file that
  `add-auth` writes has the mapper of this project only, and stays as it is:
  the stub checks nothing. So no test here can see it: say it in the
  summary.

**Two pieces, once per project**, whatever the number of clients. The
first says what a client needs, without Spring Security; the second is
the only one that knows where the token is:

| Base | `CallerToken` | `SecurityContextCallerToken` |
|---|---|---|
| `hexagonal` | `<outbound adapters>.http` | `<configuration package>` |
| `layered` | `<base package>.client` | `<base package>.config` |
| `vertical-slice` | `<base package>.shared.security` | `<base package>.shared.security` |
| `modular-monolith` | `<base package>.shared.security` | `<base package>.shared.security` |

The second one is where `add-auth` put `SecurityConfiguration`, so no
architecture rule changes for the token. A Spring Security type in a
client still breaks the build. `CallerToken` is not the `Caller` of
`add-auth`: `Caller` gives the controller or endpoint the id of who is
calling, and lives in the REST adapter in `hexagonal`, in `controller` in
`layered` and in `shared.security` in the other two; `CallerToken` gives
a client the token itself. A project may have both.

```java
/**
 * The token of whoever made the request that is being served, for the services that expect it.
 */
public interface CallerToken {

    /** The token, without the word Bearer. Raises {@link IllegalStateException} when there is no caller. */
    String value();
}
```

```java
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

/**
 * Reads the token that Spring Security validated for the current request.
 */
@Component
class SecurityContextCallerToken implements CallerToken {

    @Override
    public String value() {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof Jwt token) {
            return token.getTokenValue();
        }
        throw new IllegalStateException("There is no caller whose token can be forwarded: "
                + "this call is only possible while a request with a token is being served");
    }
}
```

**In the client**, a `CallerToken callerToken` is one more constructor
parameter and field, and each operation that expects the token starts by
reading it:

```java
@Override
public Optional<Membership> findByCustomer(UUID customerId) {
    // Outside call: without a caller nothing is sent, and it is not the loyalty service that failed.
    var token = callerToken.value();
    return call(() -> client.get().uri("/members/{customerId}", customerId).accept(MediaType.APPLICATION_JSON)
            .headers(headers -> headers.setBearerAuth(token))
            .exchange((request, response) -> {
                // as in section 1
            }));
}
```

- **Read it before `call`.** Inside, the missing caller would leave as
  unavailable, which means that another attempt may work.
- Not in `defaultHeader`, which is fixed when the application starts, nor
  in a customizer of the builder, which would send the token to every
  system the project calls.
- The call follows no redirect (section 1), so the token never goes to
  another address.
- Say in the comment of the port, or of the client's method, that it
  needs a caller.

**Without a caller** the `IllegalStateException` leaves the client as it
is, before any request. It is an error of this project and not of the
other system or of the client of the API: do not map it, so that it is a
`500` and its message is in the log. The caller is known only to the
thread that serves the request: a call made from `@Async`, a parallel
stream or a thread of its own fails the same way. Take the call out of
there.

**401 and 403** are refusals like the other 4xx, and need no exception of
their own: the same token gets the same answer. A 401 says that the other
system does not accept a token this API accepted (it expired in between,
or was not issued for that system); a 403, that the caller may not do
that there. The project's own API answers both with the `502` of
section 1. Never with its own `401`: the token is good here, and the
client would look for another in vain. If the contract gives the 403 a
meaning that the use case decides on ("the caller is not a
member"), it gets a result or an exception of its own, as section 1
says, and leaves the list of `reportsARefusal`.

**The client never writes the token to the log.** Put it in the header
and nowhere else: not in a message, a record, a span or the logging
context. Never turn on `jdk.httpclient.HttpClient.log`, which writes the
headers. What the other system sends back is out of the client's hands:
if it answers with the token in something that cannot be read, the
exception of Jackson can quote part of it. With `observability`, the
beginning of a token sent back as the whole body was seen in the span of
the call (section 8).

**Tests.** In the test of the client, `client()` passes `() -> TOKEN`,
where `TOKEN` is an invented text (`"token-of-the-caller"`), and the
class gets `@ExtendWith(OutputCaptureExtension.class)`, of
`org.springframework.boot.test.system`, like `CapturedOutput`. Write the
first two tests for each operation that sends the token:

```java
@Test
void sendsTheTokenOfTheCaller() {
    var received = new AtomicReference<String>();
    loyalty.createContext("/members", exchange -> {
        received.set(exchange.getRequestHeaders().getFirst("Authorization"));
        exchange.sendResponseHeaders(404, -1);
        exchange.close();
    });

    client().findByCustomer(CUSTOMER);

    assertThat(received).hasValue("Bearer " + TOKEN);
}

@Test
void sendsNothingWithoutACaller() {
    var requests = new AtomicInteger();
    loyalty.createContext("/", exchange -> {
        requests.incrementAndGet();
        exchange.sendResponseHeaders(404, -1);
        exchange.close();
    });
    var client = client(() -> {
        throw new IllegalStateException("no caller");
    });

    assertThatThrownBy(() -> client.findByCustomer(CUSTOMER)).isInstanceOf(IllegalStateException.class);
    assertThat(requests).hasValue(0);
}

@ParameterizedTest
@ValueSource(ints = {200, 401, 500})
void aFailureDoesNotWriteTheToken(int status, CapturedOutput output) {
    answer("/members", status, "<html>");

    assertThatThrownBy(() -> client().findByCustomer(CUSTOMER))
            .satisfies(failure -> assertThat(Throwables.getStackTrace(failure)).doesNotContain(TOKEN));

    assertThat(output).doesNotContain(TOKEN);
}
```

The third one covers a refusal, a failure and an answer that cannot be
read: neither what the client logs nor what anyone would log of its
exceptions, causes included, has the token. It does not cover an answer
that sends the token back. `Throwables` is `org.assertj.core.util.Throwables`.

An operation of the same client that does not need the token does not
read it, and has two other tests instead of the first two. In one, the
stub keeps the `Authorization` of the request, as in the first, and the
test expects `null` (`assertThat(received).hasValue(null)`). Start the
`AtomicReference` with a text (`"nothing arrived"`), so that a request
that never arrives fails the test. The other calls the operation with the
`CallerToken` that raises, and expects its answer. Both were seen to fail
when the operation sent the token.

`client()` calls a second method, `client(CallerToken callerToken)`,
which builds the client. `SecurityContextCallerToken` has a test in its
own package, without Spring:

```java
class SecurityContextCallerTokenTest {

    private final SecurityContextCallerToken callerToken = new SecurityContextCallerToken();

    @AfterEach
    void forgetTheCaller() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void givesTheTokenOfTheRequest() {
        authenticate(new JwtAuthenticationToken(
                Jwt.withTokenValue("token-of-the-caller").header("alg", "none").subject("someone").build()));

        assertThat(callerToken.value()).isEqualTo("token-of-the-caller");
    }

    @Test
    void failsOnAThreadThatServesNoRequest() {
        assertThatIllegalStateException().isThrownBy(callerToken::value);
    }

    @Test
    void failsForARequestWithoutAToken() {
        authenticate(new AnonymousAuthenticationToken("key", "anonymousUser",
                AuthorityUtils.createAuthorityList("ROLE_ANONYMOUS")));

        assertThatIllegalStateException().isThrownBy(callerToken::value);
    }

    private static void authenticate(Authentication authentication) {
        SecurityContextHolder.setContext(new SecurityContextImpl(authentication));
    }
}
```

`JwtAuthenticationToken` is in
`org.springframework.security.oauth2.server.resource.authentication`,
`AnonymousAuthenticationToken` in
`org.springframework.security.authentication`, `AuthorityUtils` in
`org.springframework.security.core.authority` and `SecurityContextImpl`
in `org.springframework.security.core.context`.

**One end-to-end test** proves that the token that arrives is the one the
other system gets. It goes in the `…ApiIntegrationTest` of the project,
once an operation reaches the call. The class gets the stub and the
`@DynamicPropertySource` of section 6, instead of a `@MockitoBean`:

```java
@Test
void theLoyaltyServiceGetsTheTokenOfTheCaller() {
    var received = new AtomicReference<String>();
    loyalty.createContext("/members", exchange -> {
        received.set(exchange.getRequestHeaders().getFirst("Authorization"));
        var body = "{\"percentOff\": 15}".getBytes(StandardCharsets.UTF_8);
        exchange.sendResponseHeaders(200, body.length);
        exchange.getResponseBody().write(body);
        exchange.close();
    });

    assertThat(mvc.post().uri("/member-coupons").header(HttpHeaders.AUTHORIZATION, user)
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"code\": \"MEMBER-2\", \"expiresAt\": \"2099-01-01T00:00:00Z\"}"))
            .hasStatus(HttpStatus.CREATED);

    assertThat(received).hasValue(user);
}
```

`user` is the real token, with its `Bearer`, that the class already gets
from `AccessTokens`. The stub is one for the whole class and refuses a
second `createContext` of the same path. Keep the `HttpContext` that
`createContext` returns in a field, and in an `@AfterEach` pass it to
`loyalty.removeContext` if it is not null, then set the field to null:
removing a path that the test did not create fails. Every test of the
class that reaches the call needs its answer. A second class configured
in another way starts Keycloak again: if `ApiSecurityIntegrationTest`
shared the context of this one, move its tests here, as a diff.

The other tests that start the application and call the use case
without a request (the ones of sections 6 and 8) have no caller. Give
them a `@MockitoBean CallerToken`, with
`given(callerToken.value()).willReturn("token-of-the-caller")`.

## 10. Build

```bash
./mvnw -B verify
```

Expected: the build passes with no new `WARN` lines, and the tests of
the client, `ApplicationTests` and `ArchitectureTest` pass. If
`ApplicationTests` fails because there is no `RestClient.Builder` bean,
the starter of section 1 is missing.

## Without Python

Only reading the manifest uses Python; follow [manifest.md](manifest.md)
to check it by hand.
