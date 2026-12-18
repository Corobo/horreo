# Generating an endpoint in a Java project

How one operation is added to the contract and implemented in each base.
The setup this relies on (the OpenAPI generator plugin, the contract
file, `ProblemDetailsHandler`) was created by the `rest-api` add-on.
Package layouts are in [java/layouts.md](java/layouts.md).

`<base package>` is `project.base-package` from the manifest. The
examples expose two use cases of a `Coupon`: `RedeemCoupon` and
`GetCoupon`.

What this skill writes on each base:

| Base | Contract | Implementation | Calls |
|---|---|---|---|
| `hexagonal` | `src/main/resources/openapi.yaml`, tag per resource | A method of `<Resource>Controller` in `<inbound adapters>.rest` | Inbound ports |
| `layered` | The same | A method of `<Resource>Controller` in `controller` | A service |
| `vertical-slice` | The same, one tag per feature | `<Feature>Endpoint` in the feature's package | The feature's handler |
| `modular-monolith` | `src/main/resources/openapi/<module>.yaml` | As the module's base says | As the module's base says |

Built: creations and actions on `hexagonal` (with `cqrs`, and with the
`clean` naming without `cqrs`), `layered`,
`vertical-slice`, and hexagonal and layered modules of a
`modular-monolith`.

**Not built yet:** reads (`GET`) and removals through this skill; `cqrs`
on `layered` and `vertical-slice`; the `onion` naming;
modules whose base is `vertical-slice`; creating the first error handler
of a module.

## Before you start

Run the build, make sure it passes, and note how many lines of its
output contain `WARN`, to compare at the end:

```bash
./mvnw -B verify
```

Then read the contract, the class that will hold the operation if it
exists, `ProblemDetailsHandler`, and the use case to expose: its input,
its result and every exception it raises on purpose.

## 1. Designing the operation

**Listings.** The listings below leave out the imports of the project's
own classes; add them. Where the project already has code of the same
kind, match its style in what the listings leave open.

Defaults to propose. Paths are plural nouns in kebab case; ids are path
parameters.

| Use case | Method and path | Success | Body of the answer |
|---|---|---|---|
| Creates something | `POST /coupons` | `201` with a `Location` header | The created resource |
| Reads one | `GET /coupons/{id}` | `200` | The resource |
| Reads many | `GET /coupons`, filters as query parameters | `200` | An array, or an object with an `items` array if it will be paged |
| Replaces a value | `PUT /coupons/{id}/discount` | `200` or `204` | The resource, or nothing |
| Does something to it | `POST /coupons/{id}/redemption` (a noun for what the action creates) | `204`, or `200` with the resource | Nothing, or the resource |
| Removes it | `DELETE /coupons/{id}` | `204` | Nothing |

A resource that belongs to another (the refunds of an order) is nested
(`/orders/{id}/refunds`) when it is only ever reached through its owner,
and top-level with the owner's id in the body (`/refunds`) when it has
its own identity and operations. Propose one and let the user choose.

If a creation is exposed and no operation reads the resource yet,
suggest that one as the next step: the `Location` header promises it.

Errors, each as a problem detail:

| Cause | Status | Shared response in the contract |
|---|---|---|
| Malformed or invalid request, `IllegalArgumentException` | `400` | `BadRequest` |
| `…NotFoundException` | `404` | `NotFound` |
| A broken business rule (`CouponAlreadyRedeemedException`) | `409` | `Conflict` |

## 2. The contract

Add to the document; never change what is there. The one exception is
the first operation of a contract that has none: it replaces the empty
`tags: []` and `paths: {}` that `rest-api` wrote. An operation with a
body that creates something:

```yaml
  /coupons:
    post:
      tags: [Coupons]
      operationId: issueCoupon
      requestBody:
        required: true
        content:
          application/json:
            schema:
              $ref: '#/components/schemas/IssueCouponRequest'
      responses:
        '201':
          description: The coupon was issued.
          headers:
            Location:
              description: Where the new coupon can be read.
              schema: { type: string, format: uri }
          content:
            application/json:
              schema:
                $ref: '#/components/schemas/CouponResponse'
        '400':
          $ref: '#/components/responses/BadRequest'
        '409':
          $ref: '#/components/responses/Conflict'
```

```yaml
    IssueCouponRequest:
      type: object
      required: [code, percentOff, expiresAt]
      properties:
        code: { type: string, minLength: 1, maxLength: 32 }
        percentOff: { type: integer, format: int32, minimum: 1, maximum: 100 }
        expiresAt: { type: string, format: date-time }
```

Two operations without a body:

```yaml
  /coupons/{id}/redemption:
    post:
      tags: [Coupons]
      operationId: redeemCoupon
      parameters:
        - $ref: '#/components/parameters/CouponId'
      responses:
        '204':
          description: The coupon was redeemed.
        '404':
          $ref: '#/components/responses/NotFound'
        '409':
          $ref: '#/components/responses/Conflict'
  /coupons/{id}:
    get:
      tags: [Coupons]
      operationId: getCoupon
      parameters:
        - $ref: '#/components/parameters/CouponId'
      responses:
        '200':
          description: The coupon.
          content:
            application/json:
              schema:
                $ref: '#/components/schemas/CouponResponse'
        '404':
          $ref: '#/components/responses/NotFound'
```

```yaml
components:
  parameters:
    CouponId:
      name: id
      in: path
      required: true
      schema: { type: string, format: uuid }
  schemas:
    CouponResponse:
      type: object
      required: [id, code, percentOff, expiresAt, redeemed]
      properties:
        id: { type: string, format: uuid }
        code: { type: string }
        percentOff: { type: integer, format: int32 }
        expiresAt: { type: string, format: date-time }
        redeemed: { type: boolean }
```

Rules:

- **Tag.** Exactly one per operation. It names the generated interface
  (`Coupons` gives `CouponsApi`). List a new tag under the top-level
  `tags`. The base section says which tag to use.
- **`operationId`** in camel case, unique in the document, the name of
  the use case with a lowercase initial. It becomes the method name.
- **A status or other enum** is a `string` with an `enum` list of the
  model's values.
- **Schemas** are named `<Thing>Response` and `<Verb><Thing>Request`.
  Reuse a response schema that already describes the resource. List the
  properties that are always present in `required`.
- **Constraints** the model enforces are repeated in the schema
  (`minLength`, `maxLength`, `minimum`, `maximum`, `pattern`,
  `minItems`): they become bean validation on the generated record, and
  a request that breaks them is answered with `400` before it reaches
  the use case. A constraint the user asks for that the model does not
  enforce is written too, and named in the summary: the API is then
  stricter than the model.
- An operation with a body, or with a constrained path or query
  parameter, can answer `400`: list `BadRequest` among its responses.
  Leave path parameters unconstrained unless the user asks otherwise.
- **Every error** the operation can answer has a response entry that
  refers to a shared response. If `components.responses` lacks one that
  is needed, add it following the shape of the others.
- A parameter used by several operations is declared once under
  `components.parameters`.

How schema types arrive in Java:

| Schema | Generated type |
|---|---|
| `string` | `String` |
| `string`, `format: uuid` | `UUID` |
| `string`, `format: date-time` | `OffsetDateTime` |
| `string`, `format: date` | `LocalDate` |
| `string` with `enum` | An enum nested in the record, `<Property>Enum`, with `fromValue(String)` |
| `integer`, `format: int32` / `int64` | `Integer` / `Long` |
| `boolean` | `Boolean` |
| `array` | `List<…>` |

An `Instant` of the application becomes an `OffsetDateTime` with
`instant.atOffset(ZoneOffset.UTC)`, and back with `.toInstant()`.

## 3. Regenerating

```bash
./mvnw -B -q generate-sources
```

The generated body parameter is named after its schema
(`issueCouponRequest`). A creation answers
`ResponseEntity.created(URI.create("/coupons/" + id)).body(…)` on every
base; the `Location` is the address of the resource whether or not an
operation to read it exists yet.

The interface is written under
`target/generated-sources/openapi/src/main/java/`, in the API package of
the base. Open it and copy the exact signature of the new method: its
name is the `operationId`, path and query parameters come first in the
order of the contract, and the body last. Never edit or commit generated
files.

If the IDE or the compiler still shows the old interface, run the
command again; the generator only runs as part of the build.

## With `auth`

**Not built yet:** this section follows the tests of the `auth` add-on;
no endpoint has been generated through it.

When the `auth` add-on is applied, every operation is secured; in every
base:

- **Contract.** List `'401'` with the `Unauthorized` response among the
  operation's responses. If it needs a role, also `'403'` with
  `Forbidden`, and add that response to `components` if the document
  does not have it yet (the `auth` reference has the listing). The
  global `security` requirement already covers the new operation.
- **Implementation.** An operation that needs a role carries
  `@PreAuthorize("hasRole('<role>')")` on its method, next to
  `@Override`. If the role is new, add it, with a user that has it, to
  the realm file in `src/test/resources/keycloak/`.
- **Web test.** The class imports `SecurityConfiguration`
  (`@Import(SecurityConfiguration.class)`) and every request carries
  `.with(jwt())`, or `.with(jwt().authorities(new SimpleGrantedAuthority("ROLE_<role>")))`
  for an operation with a role. Add a request without a role answered
  `403` when the operation has one. `jwt()` is in
  `org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors`.
- **End-to-end test.** Requests send a real token,
  `.header(HttpHeaders.AUTHORIZATION, user)`, from the tokens the test
  class already gets with `AccessTokens`; a new class imports
  `KeycloakTestConfiguration` as the existing ones do.

## 4. Base `hexagonal`

Package names depend on the manifest's `naming`; use the table in
[java/layouts.md](java/layouts.md).

**Tag:** the resource in the plural (`Coupons`). **Class:**
`<Resource>Controller` (`CouponController`) in `<inbound adapters>.rest`,
implementing the generated `CouponsApi` from `<inbound adapters>.rest.api`;
the request and response records are generated in
`<inbound adapters>.rest.model`. If the tag is new, create the
controller; otherwise add the method to the existing one.

```java
package <inbound adapters>.rest;

import java.time.ZoneOffset;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

/**
 * HTTP adapter for coupons: maps requests to the inbound ports and their results to responses.
 */
@RestController
class CouponController implements CouponsApi {

    private final RedeemCouponUseCase redeemCoupon;
    private final GetCouponQuery getCoupon;

    CouponController(RedeemCouponUseCase redeemCoupon, GetCouponQuery getCoupon) {
        this.redeemCoupon = redeemCoupon;
        this.getCoupon = getCoupon;
    }

    @Override
    public ResponseEntity<Void> redeemCoupon(UUID id) {
        redeemCoupon.redeem(new RedeemCouponCommand(new CouponId(id)));
        return ResponseEntity.noContent().build();
    }

    @Override
    public ResponseEntity<CouponResponse> getCoupon(UUID id) {
        return ResponseEntity.ok(getCoupon.get(id).map(CouponController::toResponse)
                .orElseThrow(() -> new CouponNotFoundException(new CouponId(id))));
    }

    private static CouponResponse toResponse(CouponView view) {
        return new CouponResponse(view.id(), view.code(), view.percentOff(),
                view.expiresAt().atOffset(ZoneOffset.UTC), view.redeemed());
    }
}
```

- The controller depends only on inbound ports and domain types. One
  constructor parameter per port it calls.
- Mapping lives in private static methods of the controller.
- With the `cqrs` add-on a command returns at most an id. To answer with
  the resource, call the query port after the command, as `getCoupon`
  does above.
- Without `cqrs` the rule is the same: the response holds what the use
  case returned, or what a reading use case returns when called after
  it. If neither has what the user wants in the response, offer
  `generate-use-case` for the read. Never fill a response field with a
  value the controller assumes (a status written as a constant).
- For a nested path (`/orders/{id}/returns`) the tag and the controller
  are those of the resource being created (`ReturnRequests`,
  `ReturnRequestController`), and the `Location` is the nested address
  with the new id.
- A query port that returns an `Optional` leaves "missing" to the
  caller: the controller raises the domain's not-found exception.
- A generated record may have the same simple name as a domain type.
  Import the generated one and write the domain one with its full name,
  or choose another schema name; never rename a domain type for HTTP.

**Errors.** In `ProblemDetailsHandler`, in the same package, add one
method per exception that has none yet:

```java
@ExceptionHandler(CouponNotFoundException.class)
ProblemDetail couponNotFound(CouponNotFoundException exception) {
    return problem(HttpStatus.NOT_FOUND, "Coupon not found", exception);
}

@ExceptionHandler(CouponAlreadyRedeemedException.class)
ProblemDetail couponAlreadyRedeemed(CouponAlreadyRedeemedException exception) {
    return problem(HttpStatus.CONFLICT, "Coupon already redeemed", exception);
}
```

Method names in that class must be unique; keep the existing ones and
name the new ones as they are named. An exception the controller raises
itself (not found after a query returned nothing) needs its method too.
The title is a short fixed phrase that names the problem; the detail is
the exception message.

**Web test**, `<Resource>ControllerTest` in the matching test package,
with every port of the controller replaced by a mock:

```java
package <inbound adapters>.rest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

@WebMvcTest(CouponController.class)
class CouponControllerTest {

    @Autowired
    MockMvcTester mvc;

    @MockitoBean
    RedeemCouponUseCase redeemCoupon;

    @MockitoBean
    GetCouponQuery getCoupon;

    @Test
    void redeemsACoupon() {
        assertThat(mvc.post().uri("/coupons/{id}/redemption", UUID.randomUUID()))
                .hasStatus(HttpStatus.NO_CONTENT);
    }

    @Test
    void answersConflictWhenTheCouponWasAlreadyRedeemed() {
        var id = new CouponId(UUID.randomUUID());
        willThrow(new CouponAlreadyRedeemedException(id)).given(redeemCoupon).redeem(new RedeemCouponCommand(id));

        assertThat(mvc.post().uri("/coupons/{id}/redemption", id.value()))
                .hasStatus(HttpStatus.CONFLICT)
                .hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
    }

    @Test
    void returnsACoupon() {
        var view = new CouponView(UUID.randomUUID(), "WELCOME", 10, Instant.parse("2026-01-17T10:00:00Z"), false);
        given(getCoupon.get(view.id())).willReturn(Optional.of(view));

        assertThat(mvc.get().uri("/coupons/{id}", view.id()))
                .hasStatusOk()
                .bodyJson().extractingPath("$.percentOff").isEqualTo(10);
    }

    @Test
    void answersNotFoundAsAProblem() {
        var id = UUID.randomUUID();
        given(getCoupon.get(id)).willReturn(Optional.empty());

        assertThat(mvc.get().uri("/coupons/{id}", id))
                .hasStatus(HttpStatus.NOT_FOUND)
                .hasContentType(MediaType.APPLICATION_PROBLEM_JSON)
                .bodyJson().extractingPath("$.title").isEqualTo("Coupon not found");
    }
}
```

- When a port is added to an existing controller, add its `@MockitoBean`
  to the existing test, or every test of that class fails to start.
- An operation with a body gets one more test that sends an invalid body
  and expects `400` with `application/problem+json`:

  ```java
  assertThat(mvc.post().uri("/coupons").contentType(MediaType.APPLICATION_JSON).content("""
                  {"code": "", "percentOff": 0}
                  """))
          .hasStatus(HttpStatus.BAD_REQUEST)
          .hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
  ```

- A void method that must fail is stubbed with
  `willThrow(…).given(mock).method(…)`; one that returns with
  `given(mock.method(…)).willThrow(…)`.
- A creation is asserted with `.hasStatus(HttpStatus.CREATED)` and
  `.hasHeader("Location", "/coupons/" + id)`. Stub the command for any
  input, and the query that reads the result back if the controller
  calls one:

  ```java
  given(issueCoupon.issue(any())).willReturn(new CouponId(view.id()));
  given(getCoupon.get(view.id())).willReturn(Optional.of(view));
  ```

  with `any` from `org.mockito.ArgumentMatchers`. `any()` cannot stand
  for a primitive parameter (it returns `null`): stub a method that
  takes plain values with the exact values the request carries, or with
  `anyInt()`, `anyLong()` and `any()` together.

## 5. Base `layered`

**Tag:** the resource in the plural. **Class:** `<Resource>Controller` in
`controller`, implementing the generated interface from
`controller.api`; request and response records are generated in `dto`.

```java
package <base package>.controller;

/**
 * HTTP entry point for coupons: maps requests to the service and its results to responses.
 */
@RestController
class CouponController implements CouponsApi {

    private final CouponService coupons;

    CouponController(CouponService coupons) {
        this.coupons = coupons;
    }

    @Override
    public ResponseEntity<CouponResponse> issueCoupon(IssueCouponRequest request) {
        var coupon = coupons.issue(request.code(), request.percentOff(), request.expiresAt().toInstant());
        return ResponseEntity.created(URI.create("/coupons/" + coupon.getId())).body(toResponse(coupon));
    }

    @Override
    public ResponseEntity<Void> redeemCoupon(UUID id) {
        coupons.redeem(id);
        return ResponseEntity.noContent().build();
    }

    private static CouponResponse toResponse(Coupon coupon) {
        return new CouponResponse(coupon.getId(), coupon.getCode(), coupon.getDiscount().percent(),
                coupon.getExpiresAt().atOffset(ZoneOffset.UTC), coupon.isRedeemed());
    }
}
```

`RestController` is in `org.springframework.web.bind.annotation`,
`ResponseEntity` in `org.springframework.http`. Add the method to the
controller of the tag if it exists.

An operation that answers with the changed resource returns
`ResponseEntity.ok(toResponse(coupons.redeem(id)))` instead.

- The controller calls one service and never a repository.
- It passes plain values to the service and maps the model object the
  service returns to the generated record, in a private static method.
- **Errors** go in `ProblemDetailsHandler` in `controller`, as in
  section 4. Not-found exceptions are in `exception`; exceptions for
  broken rules are in `model`.

**Web test**, `<Resource>ControllerTest` in the `controller` test
package: `@WebMvcTest(<Resource>Controller.class)` with the service as a
`@MockitoBean`, written as in section 4. Stub the service with model
objects built through their public constructors.

## 6. Base `vertical-slice`

**Tag:** the feature in PascalCase (`RedeemCoupon`), one tag per
operation, listed under the top-level `tags`. The generator then writes
one interface per feature, `RedeemCouponApi`, in `shared.api`, with the
records in `shared.api.model`.

**Class:** `<Feature>Endpoint` in `features.<feature>`, next to the
handler, package-private. One endpoint class per operation; there is
never an existing class to extend.

```java
package <base package>.features.redeemcoupon;

import java.time.ZoneOffset;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

/**
 * HTTP entry point of the feature: maps the request to the handler and its result to the response.
 */
@RestController
class RedeemCouponEndpoint implements RedeemCouponApi {

    private final RedeemCouponHandler handler;

    RedeemCouponEndpoint(RedeemCouponHandler handler) {
        this.handler = handler;
    }

    @Override
    public ResponseEntity<RedemptionResponse> redeemCoupon(UUID id) {
        var redeemed = handler.redeem(id);
        return ResponseEntity.ok(new RedemptionResponse(redeemed.id(), redeemed.redeemedAt().atOffset(ZoneOffset.UTC)));
    }
}
```

- The endpoint calls only its own handler. The handler takes and returns
  the feature's own types, never the generated records.
- If the feature does not exist, stop and offer `generate-use-case`: it
  creates the feature and its handler.
- With `cqrs` the handler is `<Feature>CommandHandler` or
  `<Feature>QueryHandler`; the endpoint is named the same either way.

**Errors.** An exception that lives in `shared` is mapped in
`ProblemDetailsHandler` in `shared.web`, as in section 4. An exception
that only this feature raises stays in the feature and is mapped by a
method of the endpoint:

```java
@ExceptionHandler(CouponNotRedeemableTodayException.class)
ProblemDetail notRedeemableToday(CouponNotRedeemableTodayException exception) {
    var problem = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, exception.getMessage());
    problem.setTitle("Coupon not redeemable today");
    return problem;
}
```

`ExceptionHandler` is in `org.springframework.web.bind.annotation`;
`ProblemDetail` and `HttpStatus` in `org.springframework.http`.

**Web test**, `<Feature>EndpointTest` in the feature's test package,
with the handler mocked:

```java
@WebMvcTest(RedeemCouponEndpoint.class)
class RedeemCouponEndpointTest {

    @Autowired
    MockMvcTester mvc;

    @MockitoBean
    RedeemCouponHandler handler;

    @Test
    void answersWithTheRedemption() {
        var id = UUID.randomUUID();
        given(handler.redeem(id)).willReturn(new RedeemedCoupon(id, Instant.parse("2026-01-10T10:00:00Z")));

        assertThat(mvc.post().uri("/coupons/{id}/redemption", id))
                .hasStatusOk().bodyJson().extractingPath("$.id").isEqualTo(id.toString());
    }

    @Test
    void answersNotFoundAsAProblem() {
        var id = UUID.randomUUID();
        given(handler.redeem(id)).willThrow(new CouponNotFoundException(id));

        assertThat(mvc.post().uri("/coupons/{id}/redemption", id))
                .hasStatus(HttpStatus.NOT_FOUND).hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
    }
}
```

with the imports and the notes of the test in section 4.

## 7. Base `modular-monolith`

Ask which module the operation belongs to, read that module's `base` in
the manifest's `[[modules]]` (`horreo_manifest.py get modules` prints
them all; a hexagonal module without a `naming` uses
`ports-and-adapters`), and follow section 4, 5 or 6 with
`<base package>.<module>` in place of `<base package>`. The differences:

- **The contract is the module's**:
  `src/main/resources/openapi/<module>.yaml`. It has its own
  `components`; do not refer to another module's document. Paths of
  different modules must not overlap: search the other documents for the
  path before adding it.
- **If the module has no contract yet**, the `rest-api` add-on has not
  been applied to it. Stop and offer `add-rest-api` for that module: it
  adds the contract, the generator execution in `pom.xml` and the
  module's error handler.
- **Errors of the module** go in the module's own
  `ProblemDetailsHandler` (the one annotated with
  `@RestControllerAdvice(basePackages = "<base package>.<module>")`), in
  the package the module's base gives it. The handler in
  `<base package>.shared.web` is for errors no module owns; do not add
  module exceptions to it. If the module has none yet (it had no
  exceptions when `rest-api` was applied), create it with the first
  exception to map:

  ```java
  /**
   * Turns the errors of the coupons module into RFC 9457 problem details.
   */
  @RestControllerAdvice(basePackages = "<base package>.coupons")
  @Order(Ordered.HIGHEST_PRECEDENCE)
  class ProblemDetailsHandler {

      @ExceptionHandler(CouponNotFoundException.class)
      ProblemDetail couponNotFound(CouponNotFoundException exception) {
          var problem = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, exception.getMessage());
          problem.setTitle("Coupon not found");
          return problem;
      }
  }
  ```

  `Order` is in `org.springframework.core.annotation` and `Ordered` in
  `org.springframework.core`. It does not extend
  `ResponseEntityExceptionHandler`: the shared handler already does.
- **The controller calls only its own module.** Data of another module
  reaches the response through the use case, never by injecting the
  other module's classes into the controller.

## 8. End-to-end test

If the project has a `…ApiIntegrationTest` (a `@SpringBootTest` with
`@AutoConfigureMockMvc`, created by `add-rest-api` when there is
`persistence`), make the new operation part of it: extend the flow of an
existing test when the operation continues it, or add one test method
with the shortest flow that reaches it. One such class serves the whole
API document, whatever resource its name mentions; do not rename it or
its existing methods. Use the API to set the state up
whenever an operation for that exists; otherwise save through the
repository or port the test can inject.

```java
@Test
void redeemsACouponOnce() {
    var location = …; // create the coupon through the API or the repository

    assertThat(mvc.post().uri(location + "/redemption")).hasStatus(HttpStatus.NO_CONTENT);
    assertThat(mvc.post().uri(location + "/redemption")).hasStatus(HttpStatus.CONFLICT);
    assertThat(mvc.get().uri(location)).bodyJson().extractingPath("$.redeemed").isEqualTo(true);
}
```

Write the set-up line out in full; the comment above only shortens this
listing. Keep it to the one flow: the details are in the web test and
the use case test.

If the project has `persistence` and no such test yet (the API had no
operation when `rest-api` was applied), create it now, in the base
package of the test sources, named after the contract's `info.title`
(`Coupons API` gives `CouponsApiIntegrationTest`):

```java
/**
 * Goes through the whole stack: HTTP, the use cases with their transactions, and PostgreSQL.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class CouponsApiIntegrationTest {

    @Autowired
    MockMvcTester mvc;

    @Test
    void redeemsACouponOnce() {
        var issued = mvc.post().uri("/coupons").contentType(MediaType.APPLICATION_JSON).content("""
                        {"code": "WELCOME10", "percentOff": 10, "expiresAt": "2099-01-01T00:00:00Z"}
                        """)
                .exchange();
        assertThat(issued).hasStatus(HttpStatus.CREATED).containsHeader("Location");
        var location = issued.getResponse().getHeader("Location");

        assertThat(mvc.post().uri(location + "/redemption")).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(mvc.post().uri(location + "/redemption")).hasStatus(HttpStatus.CONFLICT);
    }
}
```

`exchange()` keeps the response of the set-up call so that its
`Location` header can be read; the later calls are asserted directly.
`assertThat` is `org.assertj.core.api.Assertions.assertThat`,
`MockMvcTester` is in `org.springframework.test.web.servlet.assertj`,
`HttpStatus` and `MediaType` in `org.springframework.http`.
`AutoConfigureMockMvc` is in
`org.springframework.boot.webmvc.test.autoconfigure` and `SpringBootTest`
in `org.springframework.boot.test.context`. It is the only test that
proves the wiring, the transaction and the mapping to the database
together. Without `persistence`, do not create one, and say so in the
summary.

## 9. Build

```bash
./mvnw -B verify
```

Expected: the build passes with no warnings, and the web test, the
end-to-end test and `ArchitectureTest` pass.

- A compile error saying the controller "is not abstract and does not
  override abstract method" means an operation of the contract has no
  implementation: the signature differs from the generated one, or the
  operation carries a tag other than the controller's.
- A web test that answers `500` where a `4xx` was expected means the
  exception has no method in `ProblemDetailsHandler`.
- A use case port without a bean (see the summary of
  `generate-use-case`) makes the application context fail in
  `ApplicationTests` and in the end-to-end test, though not in the web
  test: the port needs its adapter before it can be exposed.

## Without Python

Only reading the manifest uses Python; follow [manifest.md](manifest.md)
to read it by hand.
