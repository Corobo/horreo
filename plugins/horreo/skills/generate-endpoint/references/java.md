# Generating an endpoint in a Java project

How one operation is added to the contract and implemented in each base.
The setup this relies on (the OpenAPI generator plugin, the contract
file, `ProblemDetailsHandler`) was created by the `rest-api` add-on.
Package layouts are in [java/layouts.md](java/layouts.md).

`<base package>` is `project.base-package` from the manifest. The
examples expose use cases of a `Coupon`: `IssueCoupon`, `RedeemCoupon`,
`GetCoupon`, `FindCouponsByDiscount`, `ListCoupons` and `DeleteCoupon`.

What this skill writes on each base:

| Base | Contract | Implementation | Calls |
|---|---|---|---|
| `hexagonal` | `src/main/resources/openapi.yaml`, tag per resource | A method of `<Resource>Controller` in `<inbound adapters>.rest` | Inbound ports |
| `layered` | The same | A method of `<Resource>Controller` in `controller` | A service |
| `vertical-slice` | The same, one tag per feature | `<Feature>Endpoint` in the feature's package | The feature's handler |
| `modular-monolith` | `src/main/resources/openapi/<module>.yaml` | As the module's base says | As the module's base says |

Built: a new error of an operation that exists, on `hexagonal` with
`cqrs` and on `layered`. One more field in the answer of an operation
that exists, which every answer carries: on `hexagonal` with `cqrs` and
without it, on `layered` without `cqrs`, on `vertical-slice` with
`cqrs`, and in a layered module with `auth`. On `hexagonal` with `cqrs`
also a second one in the same schema; with `auth`, one in a schema that
an open operation shares with others that read the caller; one in the
elements of a list, in a schema that no request uses; one that some
answers do not carry, sent as `null` (this one also cold on `layered`
without `cqrs`); and one that the view gained first, by hand. Creations
and actions on `hexagonal` (with `cqrs`, and with the `clean` naming
without `cqrs`), `layered`, `vertical-slice`, and the modules of a
`modular-monolith` on the three bases, the vertical-slice one without
`cqrs`; in a layered and in a vertical-slice module, also a read of one
resource. Reads of one resource (`GET /coupons/{id}`), reads of a list
answered as an array (`GET /coupons`) and removals
(`DELETE /coupons/{id}`) on `hexagonal` with `cqrs`, on `layered` and on
`vertical-slice`; the list takes a required query parameter on
`hexagonal` and, without `auth`, none on the other two, and a removal
that a rule refuses with `409` was built on `vertical-slice` only. A
list in pages with optional filters, on `hexagonal` with `cqrs`,
`layered` and `vertical-slice`; an error with fields of its own on
`hexagonal`, and on `layered` with `cqrs` and `auth`. Mapping a
broken constraint of a path parameter to `400`
(section 2) was built on `vertical-slice`, on a hexagonal module of a
`modular-monolith` and on `hexagonal` with the `clean` naming. An
operation without a response body answering a request that accepts only
`application/json` was built on `hexagonal`, with `cqrs` and with the
`clean` naming without it, on `layered` and on `vertical-slice`. With
`cqrs` on `vertical-slice`, in a project generated from scratch: a
creation that answers with the id, an action, a read of one resource and
a list without parameters. The same base with `cqrs` and `auth`: a
creation, an action, a read of one resource and a list with a required
query parameter. On `hexagonal` without `cqrs`, with `auth` and the
default naming: a creation that answers with what the read returns, a
read of one resource, a list without parameters and an action. The same
base and naming without `cqrs` and without `auth`: a list with a required
query parameter, a list in pages with optional filters, and a removal
that no rule refuses. On `layered` with `cqrs` and `auth`: a creation
that answers with what the read returns and has two `409`, one of them
with a `type` and a field of its own; a read of one resource, with
any valid token; a `PUT` that only the owner of the resource can use; a
removal with a role, that no rule refuses; a list in pages with a
required filter, open to everybody; and a list answered as an array, with
a required query parameter and any valid token. For an aggregate named with a Java
keyword, an action and a read of one resource on `hexagonal` with `cqrs`
and the default naming; and those
two and a creation on `hexagonal` without `cqrs`, with the default and
the `clean` naming, on `layered`, on `vertical-slice` with `cqrs` (there
also a list without parameters), and in a layered and a vertical-slice
module without `cqrs`.

**Not built yet:** a new error of an operation that exists, on the other
bases; one more field in the answer of an operation, on `vertical-slice`
without `cqrs`, inside a hexagonal or a vertical-slice module, and one
that the view of `cqrs` does not hold; one in the elements of a list,
anywhere but on `hexagonal` with `cqrs`; one that some answers do not
carry, anywhere but there and on `layered` without `cqrs`; with `auth`,
one more field on any base but `hexagonal` with `cqrs` and a layered
module; inside a module of a `modular-monolith`, lists, in
pages or not, removals, and in a hexagonal one a read of one resource;
the total of a list in pages; a removal answered `204` when the resource
does not exist; `cqrs` on `layered` without `auth`, and with it any
operation but the six of the list above; a list in pages with a required filter
anywhere else; removals and lists in pages with `cqrs` on
`vertical-slice`; the `onion` naming; `cqrs` in a module
whose base is `vertical-slice`; creating the first error handler of a
module; an error with fields of its own on `layered` without `cqrs`, on
`vertical-slice` and inside a module; mapping a
broken constraint of a path parameter to `400` on `layered`, and of a
query parameter inside a module; an aggregate named with a Java keyword
inside a hexagonal module, and in a project whose base is
`vertical-slice` without `cqrs`.

**Requests that accept only JSON.** The generated interface serves a
request only if its `Accept` header matches a media type the contract
lists for the operation, and an operation whose success has no body
(`204`) has only the media types of its error responses. The shared
error responses therefore list `application/json` next to
`application/problem+json` (section 2). With both, a request that sends
`Accept: application/json` alone is answered `204`, and `404` or `409`
with the problem detail as `application/problem+json`; so is a request
with no `Accept` header or with `*/*`. A request that accepts neither
media type (`Accept: text/plain`) is answered `406`.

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

**A name that is a Java keyword** (`Case`, `Package`, `Import`,
`Default`). The classes keep the business noun (`CaseController`,
`CaseResponse`), but no package, variable or parameter can be called
`case`: it does not compile. Put one word of the business before it, the
one the project already uses for that aggregate: the variable `legalCase`,
the package `legalcase`. Names that only contain the word are fine
(`cases`, `caseId`, the package `closecase`).

Defaults to propose. Paths are plural nouns in kebab case; ids are path
parameters.

| Use case | Method and path | Success | Body of the answer |
|---|---|---|---|
| Creates something | `POST /coupons` | `201` with a `Location` header | The created resource; on `vertical-slice` with `cqrs`, what the command returned (section 6) |
| Reads one | `GET /coupons/{id}` | `200` | The resource |
| Reads many | `GET /coupons`, what narrows the list as query parameters | `200` | An array, empty when nothing matches |
| Replaces a value | `PUT /coupons/{id}/discount` | `200` or `204` | The resource, or nothing |
| Does something to it | `POST /coupons/{id}/redemption` (a noun for what the action creates) | `204`, or `200` with the resource | Nothing, or the resource |
| Removes it | `DELETE /coupons/{id}` | `204` | Nothing |

A resource that belongs to another (the refunds of an order) is nested
(`/orders/{id}/refunds`) when it is only ever reached through its owner,
and top-level with the owner's id in the body (`/refunds`) when it has
its own identity and operations. Propose one and let the user choose.

**Data with an owner**, only with `auth`. An operation on it takes the
caller from the token, and one that names a thing of someone else answers
`404` (*The caller*, in *With `auth`*). An operation for people who may
see everybody's data is another use case, with its role and without the
owner: never one operation that looks at the role to skip the check. It
cannot share the method and the path of the first one, so it has a path
of its own: propose one and let the user choose. If its use case does not
exist, offer `generate-use-case`.

If a creation is exposed and no operation reads the resource yet,
suggest that one as the next step: the `Location` header promises it.

**A list** answers `200` with a JSON array in the order the use case
returns, and `[]` when nothing matches; never `404`. A query parameter
the use case cannot do without is `required: true`, and a request
without it is answered `400`. The whole list is returned, unless the user
asks for pages (*A list in pages*, section 2).

**A form** (`application/x-www-form-urlencoded`) in a `PUT`, a `PATCH` or
a `DELETE` needs the filter that `add-rest-api` turns off: remove
`spring.mvc.formcontent.filter.enabled: false` from `application.yaml`,
and `aBrokenFormOfAPutReachesTheOperation` from
`UnreadableParametersTest`. Without the filter the fields do not arrive;
with it, a form that cannot be decoded is a `500` again, on any path.
No operation with a form was built with this skill.

**A removal** answers `204` without a body when the resource existed and
is gone, `404` when it does not exist, and `409` when a rule of the
model refuses to remove it. Sending the same `DELETE` again therefore
answers `404`: the state of the server is the same after one request or
several, which is what makes the method idempotent, and the client is
told the truth about what it asked for. The statuses come from the use
case, which loads the resource before removing it; the endpoint never
catches the not-found exception to answer `204`. Say this when showing
the operation, because some clients expect `204` both times.

Errors, each as a problem detail:

| Cause | Status | Shared response in the contract |
|---|---|---|
| Malformed or invalid request, `InvalidValueException` ([java/invalid-values.md](java/invalid-values.md)) | `400` | `BadRequest` |
| `…NotFoundException` | `404` | `NotFound` |
| A broken business rule (`CouponAlreadyRedeemedException`, `CouponAlreadyExistsException`) | `409` | `Conflict` |
| Another service the use case calls does not answer (`…UnavailableException`) | `503` | `ServiceUnavailable` |
| Another service refuses the call (`…RefusedException`) | `502` | `BadGateway` |

The last two come from a use case that calls another service through a
client written by `generate-http-client`. Unmapped, both are a `500`.
With `auth`, every operation also lists the `503`, which the security
configuration answers (*With `auth`*).

Never map `DataIntegrityViolationException`: it covers every broken
constraint, also those that are errors of the service. If the use case
lets it out when two requests create the same thing, offer
`generate-use-case`, which turns it into the use case's own exception.

If the class mapped with JPA has a `@Version` field, every operation that
changes the aggregate or removes it can also answer `409`, because
another request changed it at the same moment. The use case does not
raise that exception; the commit does. List `'409'` with `Conflict`, and
map it once, in the class that extends
`ResponseEntityExceptionHandler`. If a
method there already maps it, keep that one with the detail below: two
for one exception stop the application.

```java
@ExceptionHandler(OptimisticLockingFailureException.class)
ProblemDetail changedMeanwhile(OptimisticLockingFailureException exception) {
    var problem = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT,
            "Another request changed it at the same moment; read it again before you retry");
    problem.setTitle("Changed at the same moment");
    return problem;
}
```

The class is `org.springframework.dao.OptimisticLockingFailureException`.
Its own message names tables and classes, so it is not the detail. One
web test covers the method: the use case raises the exception and the
answer is `409` as a problem.

## 2. The contract

Add to the document; never change what is there. There are five
exceptions. The first operation of a contract that has none replaces the
empty `tags: []` and `paths: {}` that `rest-api` wrote. And shared error
responses that list only `application/problem+json` gain a second media
type, as the rule on error responses below says. The third is the next
paragraph. The fourth is a `409` that gains fields: each operation that
raises it changes `Conflict` for a response whose schema extends the one
it had (*An error with fields of its own*, below). The fifth is the schema
of an answer that gains a field (*One more field in the answer of an
existing operation*, below).

**A new error of an existing operation.** When the use case behind an
operation gains an exception, add three things: its response in that
operation (`'409'` with `$ref: '#/components/responses/Conflict'`), its
method where the section of the base puts errors
(`ProblemDetailsHandler`, or the endpoint class for an exception of one
feature) and its web test. If the operation already lists that status,
the contract does not change. Nothing else of the operation changes, nor
of its controller or endpoint.

**One more field in the answer of an existing operation.** Clients that
exist ignore a field they do not know, so the operation keeps its method,
path, parameters and statuses, and its answer keeps every field it had.
Before writing, stop and say why if:

- the response schema already has a property with that name;
- what the use case returns (the view, or the object the controller or
  endpoint maps) does not hold the value yet. A value that has to be
  stored first is a job for `generate-migration`. With `cqrs`, a value
  that is stored, or can be computed, and that only the view lacks is not
  added by this skill either: say that the view has to gain it first. No
  skill does that on its own: it is the view record, its adapter and
  their tests, changed by hand. Never compute the field in the
  controller, nor fill it with a value the controller assumes;
- a request uses the same schema (a line that is sent and returned): the
  field would become part of the request too;
- the schema says `additionalProperties: false`: it promised that no other
  property would come.

Then change four things:

1. **The response schema**: the property, after the ones it has, and its
   name in `required` if every answer will carry it, also for what was
   stored before. An answer is written when it is asked for, so, unlike
   an event, none is left from before the change. A field that some
   answers do not carry is not in `required` and is `nullable: true`,
   because it is sent as `null`, not left out:

   ```yaml
   redeemedAt: { type: string, format: date-time, nullable: true }
   ```

   Every operation that answers with that schema gains the field: name
   them when you show the contract.
2. **The mapping.** After regenerating (section 3) the generated record has
   one more component, at the end, and the method that maps the result
   does not compile until it passes the value. A value that may be missing
   is checked before it is converted, in the view or in the object that the
   use case returned:
   `view.redeemedAt() == null ? null : view.redeemedAt().atOffset(ZoneOffset.UTC)`.
3. **The web test.** In each operation that gains the field, the test of
   the success asserts it, with a value that no other field has, or `null`
   where the answer never carries it (a creation). What the tests asserted
   before stays: it is what the clients that exist read.
   `extractingPath` checks one path only; for two or more:

   ```java
   .bodyJson()
   .hasPathSatisfying("$.percentOff", percentOff -> assertThat(percentOff).isEqualTo(10))
   .hasPathSatisfying("$.savedCents", savedCents -> assertThat(savedCents).isEqualTo(250));
   ```

   For a field that some answers do not carry, one more test asks for an
   answer without the value. On `layered`, with the check for null left out
   of the mapping, it failed, and so did the test of the creation and the
   end-to-end test:

   ```java
   assertThat(mvc.get().uri("/coupons/{id}", id)).hasStatusOk().bodyText().contains("\"redeemedAt\":null");
   ```
4. **The end-to-end test**, if the project has one: the flow that reads
   the resource asserts the field.

A field in the **request** is another matter. The clients that exist do
not send it: if it is required, each of their requests becomes a `400`,
and if it is not, somebody has to decide what its absence means in the use
case. Say so and stop. In the summary, say that a client that refuses
properties it does not know has to change before this release goes out.

An operation with a body that creates something:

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
        '400':
          $ref: '#/components/responses/BadRequest'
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
        '400':
          $ref: '#/components/responses/BadRequest'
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

A list and a removal. `/coupons` and `/coupons/{id}` are already in the
document above: a new method goes under the existing path key, next to
the methods it has, and a path is never written twice.

```yaml
  /coupons:
    get:
      tags: [Coupons]
      operationId: findCouponsByDiscount
      parameters:
        - name: percentOff
          in: query
          required: true
          schema: { type: integer, format: int32 }
      responses:
        '200':
          description: The coupons that give that discount, by code.
          content:
            application/json:
              schema:
                type: array
                items:
                  $ref: '#/components/schemas/CouponResponse'
        '400':
          $ref: '#/components/responses/BadRequest'
  /coupons/{id}:
    delete:
      tags: [Coupons]
      operationId: deleteCoupon
      parameters:
        - $ref: '#/components/parameters/CouponId'
      responses:
        '204':
          description: The coupon was deleted.
        '400':
          $ref: '#/components/responses/BadRequest'
        '404':
          $ref: '#/components/responses/NotFound'
```

**A list in pages**, only when the user asks for it. The answer is still
an array, and a page with fewer elements than `size` is the last one. The
two parameters are declared once, for every list of the document:

```yaml
  /coupons:
    get:
      tags: [Coupons]
      operationId: findCoupons
      parameters:
        - $ref: '#/components/parameters/Page'
        - $ref: '#/components/parameters/Size'
        - name: percentOff
          in: query
          description: Only the coupons that give this discount.
          schema: { type: integer, format: int32 }
      responses:
        '200':
          description: One page of the coupons, by expiry.
          content:
            application/json:
              schema:
                type: array
                items:
                  $ref: '#/components/schemas/CouponResponse'
        '400':
          $ref: '#/components/responses/BadRequest'
components:
  parameters:
    Page:
      name: page
      in: query
      description: The page to return, counted from 0. A page past the last one is empty.
      schema: { type: integer, format: int32, minimum: 0, maximum: 1000000, default: 0 }
    Size:
      name: size
      in: query
      description: The number of elements of a page. A page with fewer is the last one.
      schema: { type: integer, format: int32, minimum: 1, maximum: 100, default: 20 }
```

- `page` and `size` arrive as `Integer` and are never `null`, because they
  have a default. A filter that is not `required` arrives as `null` when
  the request does not carry it, and goes on to the use case as it is. A
  type that is converted needs a check first
  (`from == null ? null : from.toInstant()`).
- They are constrained parameters: a value out of range is a `400` through
  the `ConstraintViolationException` method described below.
- Keep the maximum of `page`. If the user wants another maximum for either,
  their product must stay below 2147483647, the largest offset the query
  takes.
- The use case has to take the two numbers. If it returns the whole list,
  offer `generate-use-case`; never cut the list in the controller.
- Do not turn an operation that already returns the whole list into a
  paged one: its clients would get fewer elements than before, without an
  error. Tell the user. If they still want it, the paged list is another
  operation, on a path of its own that the user chooses.

A new path key goes next to the other paths of the same resource; the
order of paths and of methods means nothing to the generator.

A list without parameters (`listCoupons`) has no `parameters` and no
`'400'`. A removal that a rule can refuse also lists `'409'` with
`Conflict`. When the path declares its parameters once for all its
methods (a `parameters` list directly under the path), the new method
does not repeat them.

Rules:

- **Tag.** Exactly one per operation. It names the generated interface
  (`Coupons` gives `CouponsApi`). List a new tag under the top-level
  `tags`. The base section says which tag to use.
- **`operationId`** in camel case, unique in the document, the name of
  the use case with a lowercase initial (`deleteCoupon`; on `layered`,
  where the use case is the service method `delete`, the verb and the
  resource the same way). It becomes the method name.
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
- An operation with a body, with a required query parameter, or with a
  path or query parameter that is constrained or is not a plain string
  (a `uuid`, a number, a date), can answer `400`: list `BadRequest`
  among its responses.
  Leave path parameters unconstrained unless the user asks otherwise.
- **A path or query parameter that is constrained** (`minLength`,
  `maximum`…), whether by this operation or by a path that already
  declares it for all its methods, is checked on the generated
  interface, and a request that breaks it raises
  `jakarta.validation.ConstraintViolationException`. The operation
  lists `'400'`, and its web test sends one value that breaks the
  constraint and expects `400` as a problem. `rest-api` writes the
  method of `ProblemDetailsHandler` that maps the exception; if the
  class has none (it was written before `rest-api` did), add it before
  writing the web test:

  ```java
  @ExceptionHandler(ConstraintViolationException.class)
  ProblemDetail invalidParameter(ConstraintViolationException exception) {
      return problem(HttpStatus.BAD_REQUEST, "Invalid request", exception);
  }
  ```

  In a `modular-monolith` the method goes in the handler of
  `<base package>.shared.web`, never in a module's. Without it the
  request fails with the exception unresolved instead of answering
  `400`. The detail names the operation, the parameter and the
  constraint, which the test asserts; for a `code` of at most 32
  characters in `/coupons/by-code/{code}`:

  ```java
  @Test
  void rejectsACodeLongerThanTheContractAllowsAsAProblem() {
      assertThat(mvc.get().uri("/coupons/by-code/{code}", "X".repeat(33)))
              .hasStatus(HttpStatus.BAD_REQUEST)
              .hasContentType(MediaType.APPLICATION_PROBLEM_JSON)
              .bodyJson().extractingPath("$.detail")
              .isEqualTo("getCouponByCode.code: size must be between 1 and 32");
  }
  ```

  The text after the colon is the validator's message for the
  constraint: run the test once and copy it rather than guessing it. A
  `pattern` gives `must match "^[A-Z]{3}$"`, whose quotes are escaped
  in the Java string.

  A parameter with only a `format` (`uuid`) or a type that is not a
  string (a number) is not a constrained one and needs no method: a value
  that cannot be converted is already answered `400`. The operation lists
  `'400'` all the same, and needs no web test for it. A plain string
  without constraints gives no `'400'`, unless it is a required query
  parameter, which can be missing. (A text with the character U+0000 and
  one that cannot be decoded, such as `%FF%FE`, are answered `400` too,
  and need no entry.)
- **An inline `enum` arrives as a `String`** and nothing has checked it.
  `valueOf` raises a plain `IllegalArgumentException` for a value that
  does not exist, which is a `500`. Convert it with a method of the
  model's enum that raises the exception of
  [java/invalid-values.md](java/invalid-values.md):

  ```java
  public static CouponStatus of(String name) {
      try {
          return valueOf(name);
      } catch (IllegalArgumentException _) {
          throw new InvalidValueException("A coupon status is ISSUED or REDEEMED");
      }
  }
  ```

  The operation lists `'400'`, and its web test sends one value that does
  not exist.

  `of` knows every value of the model. When the operation accepts only
  some of them, the `enum` of the contract lists those and nothing
  refuses the others: they are answered `200`, and the build passes. Add
  a `pattern` with the same values, which is checked as the constrained
  parameters above are. For a model that gained `CANCELLED`, which this
  operation does not accept:

  ```yaml
  schema: { type: string, enum: [ISSUED, REDEEMED], pattern: "^(ISSUED|REDEEMED)$" }
  ```

  and one more web test, which sends a value of the model that the
  contract does not list and expects `400` as a problem. Without the
  `pattern` that test fails. The `pattern` also refuses a value that does
  not exist, before `of` sees it, so the web test of that value no longer
  covers `of`. Built on `hexagonal` without `cqrs`, for a
  required query parameter.
- **Every error** the operation can answer has a response entry that
  refers to a shared response. If `components.responses` lacks one that
  is needed, add it following the shape of the others.
- **A shared error response that you add lists two media types**, both
  with the `Problem` schema. Those the document already has change only in
  the case described after the listing:

  ```yaml
      NotFound:
        description: The resource does not exist.
        content:
          application/problem+json:
            schema:
              $ref: '#/components/schemas/Problem'
          application/json:
            schema:
              $ref: '#/components/schemas/Problem'
  ```

  The problem detail is sent as `application/problem+json`; the second
  entry is what lets a request that accepts only `application/json`
  reach an operation without a response body. If the responses of the
  document list only `application/problem+json` (the contract was
  written before `rest-api` listed both), add the `application/json`
  entry to every one of them before adding an operation whose success
  has no body, and say so in the summary. It changes nothing in the
  interfaces generated for operations that answer with a body, and it
  also stops the `406` of the operations without one that the document
  already had.
- A parameter used by several operations is declared once under
  `components.parameters`.

**An error with fields of its own.** When the user wants the body of a
`409` to say more than its text (what is missing, since when), the
exception carries the data, and the problem gets a `type` that names it
and the data as extra members. The operation refers to a response of its
own instead of `Conflict`. The method that maps the exception is one for
the whole API, so every operation whose use case raises it changes to the
new response:

```yaml
components:
  responses:
    CouponAlreadyRedeemed:
      description: The coupon cannot be redeemed.
      content:
        application/problem+json:
          schema:
            $ref: '#/components/schemas/CouponAlreadyRedeemedProblem'
        application/json:
          schema:
            $ref: '#/components/schemas/CouponAlreadyRedeemedProblem'
  schemas:
    CouponAlreadyRedeemedProblem:
      description: It carries `redeemedAt` when its type is `urn:problem-type:coupon-already-redeemed`.
      allOf:
        - $ref: '#/components/schemas/Problem'
        - type: object
          properties:
            redeemedAt: { type: string, format: date-time }
```

```java
@ExceptionHandler(CouponAlreadyRedeemedException.class)
ProblemDetail couponAlreadyRedeemed(CouponAlreadyRedeemedException exception) {
    var problem = problem(HttpStatus.CONFLICT, "Coupon already redeemed", exception);
    problem.setType(URI.create("urn:problem-type:coupon-already-redeemed"));
    problem.setProperty("redeemedAt", exception.redeemedAt());
    return problem;
}
```

- The fields are not `required`: a status has one response in the
  contract, and the operation may answer `409` for another reason too (a
  change at the same moment). The client looks at `type`.
- If the project's problems already have types, follow their form.
- A field that may have no value is set only when it has one
  (`if (exception.redeemedAt() != null)`): `setProperty` with `null` sends
  it as `null`, which the schema does not allow. That happens when the
  field says something about a stored row, such as its id, and the
  exception comes from the constraint that refused a simultaneous
  duplicate: `generate-use-case` cannot read the row there. One more web
  test raises the exception without the value and ends in
  `.bodyJson().doesNotHavePath("$.redeemedAt")`, and the description of
  the schema says when the field is missing.
- A list of objects declares its element as a schema, and the handler maps
  each one to the generated record: `setProperty` writes what it is given,
  and a domain object would become part of the API.
- On an operation that clients already use, the `type` of the problem
  changes and the rest is added. Say it when showing the diff.
- Its web test asserts the type and the fields, which are members of the
  problem itself: `.bodyJson().extractingPath("$.redeemedAt")`. It does
  not read the contract: with the field missing from the schema, it
  still passed. Compare the two when you show the diff.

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
| A response that is an `array` | `ResponseEntity<List<…>>` |
| A query parameter | A parameter of its type (`UUID customerId`, `Integer percentOff`), `null` when it is optional, has no default and is missing |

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
name is the `operationId`, and the required parameters come first, in the
order of the contract, then a required body, and the optional parameters
last. Two parameters of the same type in the wrong order compile, and
their values are swapped. The generated method carries
annotations (`@Valid`, `@NotNull`, `@RequestParam`) on its parameters
and inside its return type (`ResponseEntity<List<@Valid CouponResponse>>`):
the implementation repeats the types and the names, not the annotations.
Never edit or commit generated files.

If the IDE or the compiler still shows the old interface, run the
command again; the generator only runs as part of the build.

## With `auth`

Built on `hexagonal`, on `layered` without `cqrs` and, with it, for the
operations that the list at the top names, and on
`vertical-slice` with `persistence`, with `cqrs` and without it. In a
`modular-monolith` without `cqrs`: a layered module, with roles and data
with an owner through `Caller`, and a vertical-slice one, with roles and
an open operation. Closing a fixed path that an open one covers was
built on `hexagonal` with `cqrs` and on `layered`; the second operation
for people who may see everybody's data, on `hexagonal` with `cqrs` and
on `vertical-slice`.

**Not built yet:** this section in a hexagonal module; closing a fixed path
that an open one covers, on `vertical-slice` and in a module; and in a
module, the second operation for people who may see everybody's data,
`Caller` in a vertical-slice one, and an open operation in a layered one.

When the `auth` add-on is applied, an operation takes any valid token
unless the user chose a role or left it open to everybody. Before adding
one that is not open, look in `SecurityConfiguration` for an open path of
the same shape: an open `GET /coupons/{id}` also opens a new
`GET /coupons/summary` (*Open to everybody*, below, says how to close
it). In every base:

- **Contract.** List `'401'` with the `Unauthorized` response and `'503'`
  with `ServiceUnavailable` among the operation's responses, also when no
  other service is called: the security configuration answers both, and
  the build already has their tests. If it needs a
  role, also `'403'` with `Forbidden`. Add to `components` the ones the
  document does not have yet, written like its other shared responses,
  with these descriptions: "The request has no valid bearer token.",
  "The token does not grant this operation." and "A service this one
  depends on does not answer.". If the `503` of a token that cannot be
  checked is already there under another name or with another text, use
  that response and do not add a second. The global `security` requirement already
  covers the new operation. In a project whose `SecurityConfiguration` has
  no filter that answers `503` (it was generated before), leave that one
  out.
- **A role.** The method carries `@PreAuthorize("hasRole('<role>')")`,
  next to `@Override`. If the role is new, add it, with a user that has
  it, to the realm file in `src/test/resources/keycloak/`, and, if that
  file has `scopeMappings`, to the `roles` of its entry: without it the
  token does not carry the role and the operation answers `403`.
  `PreAuthorize` is in `org.springframework.security.access.prepost`.
- **Open to everybody.** The operation has `security: []` in the
  contract, and one line of its own in `SecurityConfiguration`, before
  `anyRequest()`:

  ```java
  .requestMatchers(HttpMethod.GET, "/coupons/{id}/terms").permitAll()
  ```

  `HttpMethod` is in `org.springframework.http`. The operation keeps its
  `'401'` and `'503'`: a token that is sent is checked also
  there.
  If `SecurityConfiguration` has no line about `DispatcherType.ERROR` (it
  was generated before), first add
  `.dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()`
  (`jakarta.servlet.DispatcherType`) as the first rule of
  `authorizeHttpRequests`, as the security configuration of `add-auth` has
  it: without it, an unexpected error in an open operation is answered
  `401` to a request without a token.
  Never open a prefix with `/**`. An open `GET /coupons/{id}` also opens
  a fixed path of the same shape, such as `GET /coupons/summary`: when the
  contract has both, or gets the second one later, close the fixed one in
  the line before
  (`.requestMatchers(HttpMethod.GET, "/coupons/summary").authenticated()`)
  and test it without a token. If the fixed path reads the caller, that
  test does not notice a missing line: the answer was still `401`, because
  `Caller.id()` refuses too. An operation whose use case calls another
  service with the token of the caller cannot be open: a request without a
  token has none to forward, and fails with a 500.
- **The caller.** When the use case takes the id of who calls it, pass
  `Caller.id()` and nothing else. It is a small class on the HTTP side
  that reads the subject of the token: next to the controllers, or in
  `shared.security` on `vertical-slice` and `modular-monolith`. If the
  project has none, write it:

  ```java
  /**
   * Who is calling: the subject of the token of the current request.
   */
  public final class Caller {

      private Caller() {
      }

      /** The caller's id. Without a token, or with a subject that is not a UUID, the request is answered 401. */
      public static UUID id() {
          var authentication = SecurityContextHolder.getContext().getAuthentication();
          if (authentication != null && authentication.getPrincipal() instanceof Jwt token
                  && token.getSubject() != null) {
              try {
                  return UUID.fromString(token.getSubject());
              } catch (IllegalArgumentException exception) {
                  // Without the cause: an exception handler for IllegalArgumentException would match it and answer 400.
                  throw new InvalidBearerTokenException("The subject of the token is not a UUID");
              }
          }
          throw new InvalidBearerTokenException("The token has no subject");
      }
  }
  ```

  `SecurityContextHolder` is in
  `org.springframework.security.core.context`, `Jwt` in
  `org.springframework.security.oauth2.jwt` and
  `InvalidBearerTokenException` in
  `org.springframework.security.oauth2.server.resource`. The use case
  receives a plain value and never sees Spring Security. Keycloak's
  subjects are UUIDs. If the provider's are not (`auth0|…`), return the
  `String`, refuse a blank one the same way, and store it as `text`.

  An id the token gives is **not also a field of the request**, neither
  in the body nor in a parameter: anyone could write another one there.
  Leave it out also when the table of section 1 would put the owner's id
  in the body. What belongs to someone else is answered `404`, like what
  does not exist. If the use case does not take the caller's id yet, it
  is a change of the use case: offer `generate-use-case`.
- **Web test.** The class imports `SecurityConfiguration`
  (`@Import(SecurityConfiguration.class)`), and its requests carry:

  | Operation | Request | One more test |
  |---|---|---|
  | Any valid token | `.with(jwt())` | Without a token, `401`; one per class is enough |
  | A role | `.with(jwt().authorities(new SimpleGrantedAuthority("ROLE_<role>")))` | A plain `jwt()`, `403`, and the use case is not called. One per operation: it is the only thing that notices a missing annotation |
  | Reads the caller | `.with(jwt().jwt(token -> token.subject(CALLER.toString())))`, with a `UUID` constant | A plain `jwt()`, whose subject is not a UUID, `401` |
  | Open | None | None: the success path is already the test |

  `jwt()` is in
  `org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors`
  and `SimpleGrantedAuthority` in `org.springframework.security.core.authority`.
- **End-to-end test.** Requests send a real token,
  `.header(HttpHeaders.AUTHORIZATION, user)`, from the tokens the test
  class already gets with `AccessTokens`; a new class imports
  `KeycloakTestConfiguration` as the existing ones do. For data with an
  owner, a second user of the realm reads it, or sends the change, and
  gets `404`; if the realm has only `user`, add a second one without a
  role. The web test does not notice that the owner is not checked,
  because its use case is a mock: only this test and the one of the use
  case with another id do. The first
  operation with a role, and each open one, also get a test in
  `ApiSecurityIntegrationTest`: a real token without the role is answered
  `403`; an open operation answers a request without a token, and answers
  `401` to `Bearer not-a-token`.

**On `vertical-slice`** the pieces go here:

| Piece | Where |
|---|---|
| `@PreAuthorize` | The method of `<Feature>Endpoint` |
| `Caller.id()` | The same method, which passes it to the handler |
| `Caller` | `<base package>.shared.security`, next to `SecurityConfiguration` |
| The line of an open operation | `SecurityConfiguration` |
| The caller's id in the handler | An argument of a query (`handler.get(id, Caller.id())`), a field of the record of a command (`new IssueCouponCommand(Caller.id(), …)`) |
| Web test | `<Feature>EndpointTest`, with `@Import(SecurityConfiguration.class)` |

Only the endpoints and the package `shared.security` may use Spring
Security: the rule that `add-auth` appended to `ArchitectureTest`
says so. The read of an owner and the one for the staff are two features,
each with its tag, its endpoint, its handler and its view. In these
listings a coupon belongs to a customer:

```java
@Override
public ResponseEntity<CouponResponse> getMyCoupon(UUID id) {
    var coupon = handler.get(id, Caller.id());
    return ResponseEntity.ok(new CouponResponse(coupon.id(), coupon.code()));
}
```

```java
@Override
@PreAuthorize("hasRole('support')")
public ResponseEntity<CustomerCouponResponse> getAnyCoupon(UUID id) {
    var coupon = handler.get(id);
    return ResponseEntity.ok(new CustomerCouponResponse(coupon.id(), coupon.customerId(), coupon.code()));
}
```

The first is a method of `GetMyCouponEndpoint` and the second of
`GetAnyCouponEndpoint`. The second has a response schema of its own when
it says whose the thing is; otherwise both answer with the same one. Both
handlers raise the same not-found exception, which lives in `shared` and
is mapped once.

There is one endpoint class per operation, so every operation that is not
open has its own test without a token. The tests of the first one, with
the caller as the table above says:

```java
@WebMvcTest(GetMyCouponEndpoint.class)
@Import(SecurityConfiguration.class)
class GetMyCouponEndpointTest {

    private static final UUID CALLER = UUID.randomUUID();

    @Autowired
    MockMvcTester mvc;

    @MockitoBean
    GetMyCouponQueryHandler handler;

    @Test
    void answersWithTheCouponOfTheCaller() {
        var id = UUID.randomUUID();
        given(handler.get(id, CALLER)).willReturn(new MyCouponView(id, "WELCOME"));

        assertThat(mvc.get().uri("/coupons/{id}", id).with(jwt().jwt(token -> token.subject(CALLER.toString()))))
                .hasStatusOk().bodyJson().extractingPath("$.code").isEqualTo("WELCOME");
    }

    @Test
    void answersNotFoundAsAProblem() {
        var id = UUID.randomUUID();
        given(handler.get(id, CALLER)).willThrow(new CouponNotFoundException(id));

        assertThat(mvc.get().uri("/coupons/{id}", id).with(jwt().jwt(token -> token.subject(CALLER.toString()))))
                .hasStatus(HttpStatus.NOT_FOUND).hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
    }

    @Test
    void refusesATokenWhoseSubjectIsNotAnId() {
        assertThat(mvc.get().uri("/coupons/{id}", UUID.randomUUID()).with(jwt()))
                .hasStatus(HttpStatus.UNAUTHORIZED).hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
        then(handler).shouldHaveNoInteractions();
    }

    @Test
    void refusesARequestWithoutAToken() {
        assertThat(mvc.get().uri("/coupons/{id}", UUID.randomUUID()))
                .hasStatus(HttpStatus.UNAUTHORIZED).hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
    }
}
```

Those of the second send
`.with(jwt().authorities(new SimpleGrantedAuthority("ROLE_support")))`,
and a plain `jwt()` in the test that expects `403` and no call to the
handler.

The handler is a mock in both, so **no web test notices that the owner is
not checked**. Two other tests do. The one of the handler
(`GetMyCouponQueryHandlerTest`) saves a coupon and asks for it with
another customer's id, and expects the not-found exception: write it if it
is missing. The end-to-end test goes through both operations, and the user
of the role is the second user. While the second operation does not exist,
leave its line out; if the realm has only `user`, add a second user without
a role to the realm file and send the token of that one where `404` is
expected:

```java
@Test
void onlyItsOwnerAndTheSupportReadACoupon() {
    var location = …; // issue a coupon through the API with the token of user

    assertThat(mvc.get().uri(location).header(HttpHeaders.AUTHORIZATION, user)).hasStatusOk();
    assertThat(mvc.get().uri(location).header(HttpHeaders.AUTHORIZATION, support)).hasStatus(HttpStatus.NOT_FOUND)
            .hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
    assertThat(mvc.get().uri("/support" + location).header(HttpHeaders.AUTHORIZATION, support)).hasStatusOk();
}
```

Here the second operation is `GET /support/coupons/{id}`. The test of
`ApiSecurityIntegrationTest` for the first operation with a role sends it
the token of `user`, with any id, and expects `403`.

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
- With the `cqrs` add-on a command returns nothing, an id or a small
  result of its own, which the controller maps to the response. To answer
  with the resource, call the query port after the command, as `getCoupon`
  does above.
- Without `cqrs` the rule is the same: the response holds what the use
  case returned, or what a reading use case returns when called after
  it. If neither has what the user wants in the response, offer
  `generate-use-case` for the read. Never fill a response field with a
  value the controller assumes (a status written as a constant).
- Without `cqrs` a use case that reads one thing usually returns the
  aggregate and raises the not-found exception itself. The controller
  then maps the aggregate to the response and raises nothing:
  `ResponseEntity.ok(toResponse(getCoupon.get(new CouponId(id))))`, with
  a `toResponse(Coupon coupon)`. Its web test stubs
  `given(getCoupon.get(id)).willReturn(coupon)` and
  `.willThrow(new CouponNotFoundException(id))`, without an `Optional`;
  there `id` is a `CouponId`. A list maps each aggregate the same way.
- For a nested path (`/orders/{id}/returns`) the tag and the controller
  are those of the resource being created (`ReturnRequests`,
  `ReturnRequestController`), and the `Location` is the nested address
  with the new id.
- A query port that returns an `Optional` leaves "missing" to the
  caller: the controller raises the domain's not-found exception.
- A generated record may have the same simple name as a domain type.
  Import the generated one and write the domain one with its full name,
  or choose another schema name; never rename a domain type for HTTP.

A list and a removal are two more methods of the same controller, each
with its port as one more field and constructor parameter:

```java
    @Override
    public ResponseEntity<List<CouponResponse>> findCouponsByDiscount(Integer percentOff) {
        return ResponseEntity.ok(findCouponsByDiscount.find(percentOff).stream()
                .map(CouponController::toResponse).toList());
    }

    @Override
    public ResponseEntity<Void> deleteCoupon(UUID id) {
        deleteCoupon.delete(new DeleteCouponCommand(new CouponId(id)));
        return ResponseEntity.noContent().build();
    }
```

`findCouponsByDiscount` is a `FindCouponsByDiscountQuery` and
`deleteCoupon` a `DeleteCouponUseCase`; `List` is `java.util.List`. The
list is mapped element by element with the method that maps one, in the
order the query returns; the controller does not sort or filter. In
pages it is `findCoupons.find(percentOff, page, size)`, in a method whose
parameters follow the order of the contract
(`findCoupons(Integer page, Integer size, Integer percentOff)`); a
`percentOff` that is required comes first (section 3). The
removal passes the id on and lets the use case's not-found exception
through.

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
    void redeemsACouponForARequestThatAcceptsOnlyJson() {
        assertThat(mvc.post().uri("/coupons/{id}/redemption", UUID.randomUUID()).accept(MediaType.APPLICATION_JSON))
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
    void answersConflictAsAProblemToARequestThatAcceptsOnlyJson() {
        var id = new CouponId(UUID.randomUUID());
        willThrow(new CouponAlreadyRedeemedException(id)).given(redeemCoupon).redeem(new RedeemCouponCommand(id));

        assertThat(mvc.post().uri("/coupons/{id}/redemption", id.value()).accept(MediaType.APPLICATION_JSON))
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
- Every operation whose success has no body, a removal included, gets
  the two tests above that accept only `application/json`: one answered
  `204` and one answered with an error of the operation as a problem.
  Both are answered `406` while an error response of the operation
  lists only `application/problem+json`. An operation with no error
  response has no media type at all and needs neither.
- A list is tested with one element, with none and, when it has a
  required parameter, without the parameter:

  ```java
  @Test
  void returnsTheCouponsWithADiscount() {
      var view = new CouponView(UUID.randomUUID(), "WELCOME", 10, Instant.parse("2026-01-17T10:00:00Z"), false);
      given(findCouponsByDiscount.find(10)).willReturn(List.of(view));

      assertThat(mvc.get().uri("/coupons").queryParam("percentOff", "10"))
              .hasStatusOk()
              .bodyJson().extractingPath("$[0].id").isEqualTo(view.id().toString());
  }

  @Test
  void returnsAnEmptyListWhenNoCouponHasTheDiscount() {
      assertThat(mvc.get().uri("/coupons").queryParam("percentOff", "50"))
              .hasStatusOk()
              .bodyJson().isLenientlyEqualTo("[]");
  }

  @Test
  void rejectsAListingWithoutADiscountAsAProblem() {
      assertThat(mvc.get().uri("/coupons"))
              .hasStatus(HttpStatus.BAD_REQUEST)
              .hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
  }
  ```

  A mock that was not stubbed returns an empty list, which is what the
  second test relies on. `queryParam` takes strings.
- A list in pages is tested with no parameter, which proves the defaults,
  with every parameter, and with each limit broken. If it has a required
  filter, all of these send it, and one more leaves it out and expects
  `400`:

  ```java
  @Test
  void listsTheFirstPageWhenTheRequestDoesNotAskForOne() {
      var view = new CouponView(UUID.randomUUID(), "WELCOME", 10, Instant.parse("2026-01-17T10:00:00Z"), false);
      given(findCoupons.find(null, 0, 20)).willReturn(List.of(view));

      assertThat(mvc.get().uri("/coupons"))
              .hasStatusOk()
              .bodyJson().extractingPath("$[0].id").isEqualTo(view.id().toString());
  }

  @ParameterizedTest
  @CsvSource(textBlock = """
          page, -1,  findCoupons.page: must be greater than or equal to 0
          page, 1000001, findCoupons.page: must be less than or equal to 1000000
          size, 0,   findCoupons.size: must be greater than or equal to 1
          size, 101, findCoupons.size: must be less than or equal to 100
          """)
  void rejectsAPageOutOfRangeAsAProblem(String parameter, String value, String detail) {
      assertThat(mvc.get().uri("/coupons").queryParam(parameter, value))
              .hasStatus(HttpStatus.BAD_REQUEST)
              .hasContentType(MediaType.APPLICATION_PROBLEM_JSON)
              .bodyJson().extractingPath("$.detail").isEqualTo(detail);
  }
  ```

  `ParameterizedTest` is in `org.junit.jupiter.params` and `CsvSource` in
  `org.junit.jupiter.params.provider`.
- A removal is tested for `204`, checking that the use case was called
  (nothing in the answer shows it), and for each error status:

  ```java
  @Test
  void deletesACoupon() {
      var id = UUID.randomUUID();

      assertThat(mvc.delete().uri("/coupons/{id}", id)).hasStatus(HttpStatus.NO_CONTENT);

      then(deleteCoupon).should().delete(new DeleteCouponCommand(new CouponId(id)));
  }

  @Test
  void answersNotFoundWhenTheCouponToDeleteDoesNotExist() {
      var id = new CouponId(UUID.randomUUID());
      willThrow(new CouponNotFoundException(id)).given(deleteCoupon).delete(new DeleteCouponCommand(id));

      assertThat(mvc.delete().uri("/coupons/{id}", id.value()))
              .hasStatus(HttpStatus.NOT_FOUND)
              .hasContentType(MediaType.APPLICATION_PROBLEM_JSON)
              .bodyJson().extractingPath("$.title").isEqualTo("Coupon not found");
  }
  ```

  `then` is `org.mockito.BDDMockito.then`.
- An operation with a body gets one more test that sends an invalid body
  and expects `400` with `application/problem+json`:

  ```java
  assertThat(mvc.post().uri("/coupons").contentType(MediaType.APPLICATION_JSON).content("""
                  {"code": "", "percentOff": 0}
                  """))
          .hasStatus(HttpStatus.BAD_REQUEST)
          .hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
  ```

- The first operation of the project that takes a body with a text gets
  three more tests, unless a web test has them already (search the test
  sources for `u0000`):
  - a text with the character U+0000 (`\\u0000` in a Java text block, with
    both backslashes), in a body that the contract accepts in the rest, is
    answered `400` as a problem, and the use case is not called:
    `then(<use case>).shouldHaveNoInteractions()`;
  - an `InvalidValueException` of the use case is answered `400` as a
    problem, with its message in `$.detail`. Send a body that the contract
    accepts and assert that message: a body the contract refuses is a
    `400` too, without reaching the use case;
  - an `IllegalArgumentException` of the use case is taken by no handler.
    Send a body that the contract accepts, end the request with
    `.exchange()` and assert on its result:
    `assertThat(result.getUnresolvedException()).hasMessageContaining("<its message>")`.
    Do not assert its type: it is the `ServletException` that wraps the
    original.

  In a project generated before `RequestText` or `InvalidValueException`
  existed, leave out those that do not apply.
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

    @Override
    public ResponseEntity<CouponResponse> getCoupon(UUID id) {
        return ResponseEntity.ok(toResponse(coupons.get(id)));
    }

    @Override
    public ResponseEntity<List<CouponResponse>> listCoupons() {
        return ResponseEntity.ok(coupons.list().stream().map(CouponController::toResponse).toList());
    }

    @Override
    public ResponseEntity<Void> deleteCoupon(UUID id) {
        coupons.delete(id);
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

- The controller calls one service (with `cqrs`, the two of the
  resource, as below) and never a repository.
- A read of one resource and a removal pass the id to the service and
  let its not-found exception through; a list is mapped element by
  element, in the order the service returns.
- It passes plain values to the service and maps the model object the
  service returns to the generated record, in a private static method.
- **Errors** go in `ProblemDetailsHandler` in `controller`, as in
  section 4. The exceptions the service raises (not found, a duplicate)
  are in `exception`; those the model raises for its own rules are in
  `model`.

**With `cqrs`** the controller has two fields, a `CouponCommandService`
and a `CouponQueryService`, and `toResponse` takes the `CouponView`. A
command returns nothing or an id, so an operation that answers with the
resource calls the command and then the query:

```java
@Override
public ResponseEntity<CouponResponse> issueCoupon(IssueCouponRequest request) {
    var id = commands.issue(request.code(), request.percentOff(), request.expiresAt().toInstant());
    return ResponseEntity.created(URI.create("/coupons/" + id)).body(toResponse(queries.get(id)));
}
```

If the query service cannot read one yet, offer `generate-use-case`. The
web test has a `@MockitoBean` for each service and stubs both: the
command with the id of a view, and `queries.get(view.id())` with that
view. Where the tests below build a model object, it builds the view.

**Web test**, `<Resource>ControllerTest` in the `controller` test
package: `@WebMvcTest(<Resource>Controller.class)` with the service as a
`@MockitoBean`, written as in section 4. Stub the service with model
objects built through their public constructors. The service returns
the object or raises, so a read of one resource is stubbed without an
`Optional`, and a list and a removal as below:

```java
@Test
void returnsACoupon() {
    var coupon = new Coupon(UUID.randomUUID(), "WELCOME", new Discount(10), Instant.parse("2026-01-17T10:00:00Z"),
            Instant.parse("2026-01-10T10:00:00Z"));
    given(coupons.get(coupon.getId())).willReturn(coupon);

    assertThat(mvc.get().uri("/coupons/{id}", coupon.getId()))
            .hasStatusOk()
            .bodyJson().extractingPath("$.code").isEqualTo("WELCOME");
}

@Test
void answersNotFoundAsAProblem() {
    var id = UUID.randomUUID();
    given(coupons.get(id)).willThrow(new CouponNotFoundException(id));

    assertThat(mvc.get().uri("/coupons/{id}", id))
            .hasStatus(HttpStatus.NOT_FOUND)
            .hasContentType(MediaType.APPLICATION_PROBLEM_JSON)
            .bodyJson().extractingPath("$.title").isEqualTo("Coupon not found");
}

@Test
void listsTheCoupons() {
    given(coupons.list()).willReturn(List.of(
            new Coupon(UUID.randomUUID(), "WELCOME", new Discount(10), Instant.parse("2026-01-17T10:00:00Z"),
                    Instant.parse("2026-01-10T10:00:00Z"))));

    assertThat(mvc.get().uri("/coupons"))
            .hasStatusOk()
            .bodyJson().extractingPath("$[0].code").isEqualTo("WELCOME");
}

@Test
void deletesACoupon() {
    var id = UUID.randomUUID();

    assertThat(mvc.delete().uri("/coupons/{id}", id)).hasStatus(HttpStatus.NO_CONTENT);

    then(coupons).should().delete(id);
}

@Test
void answersNotFoundWhenTheCouponToDeleteDoesNotExist() {
    var id = UUID.randomUUID();
    willThrow(new CouponNotFoundException(id)).given(coupons).delete(id);

    assertThat(mvc.delete().uri("/coupons/{id}", id))
            .hasStatus(HttpStatus.NOT_FOUND)
            .hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
}
```

`then` and `willThrow` are in `org.mockito.BDDMockito`. Add the tests
of section 4 for the empty list and, when it has a required parameter,
for a request without it.

A list in pages passes its parameters on
(`coupons.list(percentOff, page, size)`) and has the tests of section 4
for it.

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
- With `cqrs` the response holds what the command returned and nothing
  else: reading the resource is another feature, which this endpoint may
  not call. A command that returns nothing is answered `204`. A creation
  returns the id, so it answers `201` with the `Location` header and a
  schema of its own with that id, and the client reads the rest there:

  ```java
  @Override
  public ResponseEntity<IssuedCouponResponse> issueCoupon(IssueCouponRequest issueCouponRequest) {
      var id = handler.issue(new IssueCouponCommand(issueCouponRequest.code(), issueCouponRequest.percentOff(),
              issueCouponRequest.expiresAt().toInstant()));
      return ResponseEntity.created(URI.create("/coupons/" + id)).body(new IssuedCouponResponse(id));
  }
  ```

  Never fill a response field with a value the endpoint assumes. If the
  user wants more in the answer, the command returns a small result of
  its own: offer `generate-use-case`.
- Several features share a path when they are methods of the same
  resource (`GetCoupon` and `DeleteCoupon` on `/coupons/{id}`): each
  method carries the tag of its own feature.

A read of one resource is the first listing with a handler that
returns its record (`handler.get(id)`) and `ResponseEntity.ok(…)`; its
web test stubs `given(handler.get(id)).willReturn(…)` and
`.willThrow(new CouponNotFoundException(id))`, as the test below does.
A list and a removal are endpoints of their own features. The list maps
each record of the handler to the generated record:

```java
@RestController
class ListCouponsEndpoint implements ListCouponsApi {

    private final ListCouponsHandler handler;

    ListCouponsEndpoint(ListCouponsHandler handler) {
        this.handler = handler;
    }

    @Override
    public ResponseEntity<List<CouponResponse>> listCoupons() {
        return ResponseEntity.ok(handler.list().stream()
                .map(line -> new CouponResponse(line.id(), line.code(), line.percentOff(),
                        line.expiresAt().atOffset(ZoneOffset.UTC), line.redeemed()))
                .toList());
    }
}
```

```java
@RestController
class DeleteCouponEndpoint implements DeleteCouponApi {

    private final DeleteCouponHandler handler;

    DeleteCouponEndpoint(DeleteCouponHandler handler) {
        this.handler = handler;
    }

    @Override
    public ResponseEntity<Void> deleteCoupon(UUID id) {
        handler.delete(id);
        return ResponseEntity.noContent().build();
    }
}
```

Each has the package line, the doc comment and the imports of the first
listing, with `java.util.List` for the list. If the handler's record
lacks something the response schema requires, the read use case is the
one to extend, not the endpoint. A list in pages calls
`handler.list(percentOff, page, size)` and has the tests of section 4 for
it. A response schema that
already describes the resource is reused by every feature that answers
with it; build it from this feature's own record.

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

with the imports and the notes of the test in section 4. For a list and
a removal:

```java
@WebMvcTest(ListCouponsEndpoint.class)
class ListCouponsEndpointTest {

    @Autowired
    MockMvcTester mvc;

    @MockitoBean
    ListCouponsHandler handler;

    @Test
    void answersWithEveryCoupon() {
        given(handler.list()).willReturn(List.of(
                new CouponLine(UUID.randomUUID(), "WELCOME", 10, Instant.parse("2026-01-17T10:00:00Z"), false)));

        assertThat(mvc.get().uri("/coupons")).hasStatusOk().bodyJson().extractingPath("$[0].code").isEqualTo("WELCOME");
    }

    @Test
    void answersWithAnEmptyArrayWhenThereIsNone() {
        assertThat(mvc.get().uri("/coupons")).hasStatusOk().bodyJson().isLenientlyEqualTo("[]");
    }
}
```

```java
@WebMvcTest(DeleteCouponEndpoint.class)
class DeleteCouponEndpointTest {

    @Autowired
    MockMvcTester mvc;

    @MockitoBean
    DeleteCouponHandler handler;

    @Test
    void answersNoContentWhenTheCouponIsDeleted() {
        var id = UUID.randomUUID();

        assertThat(mvc.delete().uri("/coupons/{id}", id)).hasStatus(HttpStatus.NO_CONTENT);

        then(handler).should().delete(id);
    }

    @Test
    void answersNotFoundAsAProblem() {
        var id = UUID.randomUUID();
        willThrow(new CouponNotFoundException(id)).given(handler).delete(id);

        assertThat(mvc.delete().uri("/coupons/{id}", id)).hasStatus(HttpStatus.NOT_FOUND)
                .hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
    }

    @Test
    void answersConflictWhenTheCouponWasRedeemed() {
        var id = UUID.randomUUID();
        willThrow(new CouponAlreadyRedeemedException(id)).given(handler).delete(id);

        assertThat(mvc.delete().uri("/coupons/{id}", id)).hasStatus(HttpStatus.CONFLICT)
                .hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
    }
}
```

`then` and `willThrow` are in `org.mockito.BDDMockito`. The last test
exists only when a rule can refuse the removal; its exception, raised by
the entity, lives in `shared` and is mapped in `shared.web`.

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

Extend an existing method only while its name still says what it
does; otherwise add a method, since existing ones are not renamed.

A list is asserted on what the test itself created, because every test
of the class writes to the same database and nothing is rolled back. A
removal is followed to its end: gone, and gone for a second request too.

```java
@Test
void listsACoupon() {
    var location = …; // create a coupon with the code AUTUMN25 through the API

    assertThat(mvc.get().uri("/coupons")).hasStatusOk().bodyJson()
            .extractingPath("$[?(@.code == 'AUTUMN25')]").asArray().hasSize(1);
}

@Test
void deletesACoupon() {
    var location = …; // create a coupon through the API

    assertThat(mvc.delete().uri(location)).hasStatus(HttpStatus.NO_CONTENT);
    assertThat(mvc.get().uri(location)).hasStatus(HttpStatus.NOT_FOUND);
    assertThat(mvc.delete().uri(location)).hasStatus(HttpStatus.NOT_FOUND)
            .hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
}
```

- Give what the test creates a value no other test of the class uses,
  or a random one; a random value is put into the filter with
  `"$[?(@.code == '%s')]".formatted(code)`.
- A list narrowed by a parameter the test controls (a customer id it
  generated) can be asserted whole instead:
  `mvc.get().uri("/coupons").queryParam("percentOff", "25")` with
  `.extractingPath("$.length()").isEqualTo(1)`. A list in pages needs such
  a parameter: what the test created may not be on the first page.
- Leave out the request that reads the resource when no operation reads
  it yet, and add the list to the removal's flow (absent afterwards)
  when the API has both.
- A refusal that cannot be set up through the API or a repository the
  test can inject (it needs an event from a broker) stays in the web
  test and the use case test; say so in the summary.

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

Expected: the build passes with no new warnings, and the web test, the
end-to-end test and `ArchitectureTest` pass. The `WARN` lines of
`org.hibernate.orm.jdbc.error` that a `…ConcurrencyIntegrationTest`
leaves are expected.

With several operations in one run, this build runs once, after the
last. After each one, run its web test and the architecture tests, for
example `./mvnw -B test -Dtest='CouponControllerTest,ArchitectureTest'`.

- A compile error saying the controller "is not abstract and does not
  override abstract method" means an operation of the contract has no
  implementation: the signature differs from the generated one, or the
  operation carries a tag other than the controller's.
- A web test that answers `500` where a `4xx` was expected, or fails
  with "Request failed unexpectedly" and the exception itself, means the
  exception has no method in `ProblemDetailsHandler`.
- A web test that answers `406` where `204` or an error of the operation
  was expected means a shared error response the operation refers to
  lists only `application/problem+json`.
- A use case port without a bean (see the summary of
  `generate-use-case`) makes the application context fail in
  `ApplicationTests` and in the end-to-end test, though not in the web
  test: the port needs its adapter before it can be exposed.

## Without Python

Only reading the manifest uses Python; follow [manifest.md](manifest.md)
to read it by hand.
