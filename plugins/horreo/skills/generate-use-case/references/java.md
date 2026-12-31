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

Built: commands that create and change on every base, with
`persistence`; commands that remove, and queries that return a list, in
`hexagonal` with `cqrs`, in `layered` and in `vertical-slice` (a removal
that a rule of the model refuses, on `vertical-slice` only; the list
takes an argument in `hexagonal` and none in the other two); queries
that return one thing in `hexagonal`, with `cqrs` and without it, in
`layered` and in `vertical-slice`; commands in `hexagonal` with the
`clean` naming, without `cqrs`; hexagonal, layered and vertical-slice
modules of a `modular-monolith`, without `cqrs`, in the last two also a
query that returns one thing; a command that creates unless the thing
exists, in `hexagonal` (the base with `cqrs`, and a module of a
`modular-monolith` without it) and in `layered`, also with a domain
event that is published only when it stored the thing, and in
`vertical-slice`, with `cqrs` (also in a module) and without it; the
same command for an aggregate with child rows, in `hexagonal` with
`cqrs` (with a domain event), `layered` and `vertical-slice`; the
refusal of a duplicate when two requests arrive at the same time, for a
`unique` and for a natural key, in `hexagonal` with `cqrs`, `layered`
(also for a rename) and `vertical-slice`; the same refusal for a
`unique`, in `hexagonal` without `cqrs`, with the `ports-and-adapters`
and the `clean` naming, and inside a layered module; the refusal of a
natural key for an aggregate with child rows, in `hexagonal` with `cqrs`
(with a domain event) and `layered`; a command that returns a result of
its own, in `hexagonal` with `cqrs`; a list in pages with optional
filters, in `hexagonal` with `cqrs`, `layered` and `vertical-slice`;
`cqrs` on `vertical-slice`, in a project generated from scratch: a
command that creates, one that changes, a query that returns one thing,
one that returns a list without arguments, and the query for the ids and
the command for one id of a job; the same two for a job, a list
without arguments, one with a required argument, a list in pages with
optional filters, and a removal that no rule refuses, in `hexagonal`
without `cqrs` (the last three with the `ports-and-adapters` naming);
`cqrs` on `layered`: a
command that creates and refuses a duplicate, also a simultaneous one,
one that creates unless the thing exists, two that change, a query that
returns one thing, the ids for a job, a removal that no rule refuses, a
list with a required argument, a list in pages with a required filter, and, with `auth`, a command that
refuses the thing of somebody else; with `auth`, in `hexagonal`
with `cqrs`, a query of one thing over a view and a list, both by owner
(also cold), and a command that refuses the thing of somebody else; for
an aggregate named with a Java keyword, a command that changes it, a
query that returns one, and a command that creates it and whose verb is
a keyword too, in `hexagonal` with `cqrs` and the `ports-and-adapters`
naming, in `hexagonal` without `cqrs` with that naming and with `clean`,
in `layered`, in `vertical-slice` with `cqrs`, and inside a layered
module; inside a vertical-slice module the same, without a verb that is
a keyword.

**Not built yet:** a use case left unregistered because its port has no
adapter (no `persistence`); `cqrs` on `layered` and on `vertical-slice`
for every other kind of use case (a command that returns a result of its
own; on `layered`, a list without arguments, one in pages with
optional filters, and a removal that a rule refuses; on `vertical-slice`,
removals, lists in pages, and a command that refuses a duplicate);
removals, and
queries that return a list, inside a module of a
`modular-monolith`, in pages or not; a list that is not paged without
arguments in `hexagonal` with `cqrs`, and with an argument in `layered`
without `cqrs` and in `vertical-slice`; a query that returns one thing inside a hexagonal
module of a `modular-monolith`; a removal that records a domain event;
the total of a list in pages; a list in pages over a projection of
`add-projections`; the `onion` naming; a command that creates
unless the thing exists, or one that refuses a natural key that exists,
for an event-sourced aggregate, and either of them for an aggregate with
child rows in `hexagonal` without `cqrs` and inside a module of a
`modular-monolith`; that refusal of a natural key with a domain event in
`layered`, and for an aggregate with child rows in `vertical-slice`; a
command that creates unless the thing exists with a domain event, inside
a layered or a vertical-slice module of a `modular-monolith`; the
refusal of a simultaneous duplicate inside a hexagonal or a
vertical-slice module, and for a natural key also in `hexagonal` without
`cqrs` or with the `clean` naming and inside a layered module; an
aggregate named with a Java keyword, or a verb that is one, inside a
hexagonal module and in `vertical-slice` without `cqrs`, and a verb that
is one inside a vertical-slice module.

## Before you start

Run the build, make sure it passes, and note how many lines of its
output contain `WARN`, to compare at the end:

```bash
./mvnw -B verify
```

## 1. Conventions for every base

**Listings.** The listings below leave out the imports of the project's
own classes; add them. `DatabaseConfiguration`, which each `@DataJpaTest`
imports, is in the base package of the test sources; if the project does
not have it, they import `TestcontainersConfiguration`, from the same
package, like its other tests. Where the project already has code of the
same kind, match its style in what the listings leave open.

**Names.** A use case is a verb and a noun: `RedeemCoupon`,
`FindOpenRefunds`. Everything it brings carries that name. If the
aggregate's name is a Java keyword (`Case`), the classes keep it
(`CloseCaseHandler`), but a variable, a parameter or the package
`shared.<concept>` takes the word that `generate-aggregate` puts before
it (`legalCase`, `shared.legalcase`; *A name that is a Java keyword*).
If the verb is a Java keyword (`ReturnOrder`), no method can have it as
its whole name: `return(…)` does not compile. The method of the port,
the service, the handler or the aggregate is then the whole name of the
use case (`returnOrder`).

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

**Data that has an owner**, only with `auth`. The id of who calls
arrives like any other input (a field of the command, an argument of the
query or of the service method): the use case never reads the token. What
belongs to someone else is answered as if it did not exist. `add-auth`
(*Data that has an owner*, in *Who may call each operation*) shows the
filter on a loaded aggregate and describes the test, which asks with
another id. A query that reads a view (`hexagonal` with `cqrs`) needs the
owner's id in the view and filters what the read port found
(`views.findById(couponId).filter(coupon -> coupon.customerId().equals(callerId))`):
its test expects an empty `Optional`, and the controller raises the
exception. A list by owner is a finder of the read port
(`findByCustomer(UUID customerId)`). `generate-endpoint` (*The caller*,
in *With `auth`*) passes the id, and says on which bases that was built.

**What a command returns.** Nothing, or the id of what it created. It
returns a small result of its own only when the user, or the caller being
written, needs to know what the command did: a listener that has to log
what was short, an API that answers with it. In `hexagonal` it is a
record next to the port (section 2) and in `vertical-slice` a record of
the feature (section 4); in `layered` without `cqrs` the method returns
the model object instead. The record holds what this call decided, not a
copy of the aggregate, and a rule that refuses still raises its
exception. An exception undoes the transaction: an outcome that has to
stay stored is returned instead.

**A use case that calls another service** over HTTP has no transaction:
one would hold a connection of the pool while the other system answers.
It calls first, and stores what it found in a transaction of its own: a
second use case on `hexagonal`, a `TransactionTemplate` on the other
bases (never a `@Transactional` method of the same class, which Spring
does not see). `generate-http-client` writes the client, and shows both
shapes; if the project has no client for that system, name it.

When the call has an effect on the other system (it takes money, it
books a place), that order leaves a gap: if the service stops between
the call and the store, the other system has done it and nothing here
says that there is something to look up. No skill writes the whole way
around it. What they write are two pieces: a job that makes the call for
each thing that is pending, and makes it again on the next run
(`add-scheduled-jobs`, *When every one calls another system*, which says
on which bases it was built), and a call that carries a key, so that a
second attempt can be told from a new request (`generate-http-client`,
*A call that changes something*). The rest is the user's design: the
state that says the work is pending, stored before any call, what ends
it, and which stored id is the key. The two pieces were run together on
`hexagonal` with `cqrs`: the service was killed between the call and the
store, and the next run repeated the call with the same key. The job
still calls first and stores afterwards, so it may repeat a call that
was already done. That is safe only if the contract of the other system
lets a caller repeat it (*Attempts*, in `generate-http-client`); if it
does not, these pieces do not cover the gap.

**A command that creates** builds the aggregate through its factory or
constructor, saves it and returns its id (or, on the bases whose
handlers and services return data, what was stored):

```java
var coupon = Coupon.issue(CouponId.newId(), command.code(), command.discount(), command.expiresAt(), clock.instant());
coupons.save(coupon);
return coupon.id();
```

**A command that removes** deletes the aggregate for good. It loads it
first, like every other command, so that removing something that does
not exist raises the same `<Aggregate>NotFoundException`:

```java
var coupon = coupons.findById(id).orElseThrow(() -> new CouponNotFoundException(id));
coupon.checkCanBeDeleted();
coupons.delete(coupon.id());
```

(`coupons.delete(coupon)` where the repository is a Spring Data
interface, as the sections of `layered` and `vertical-slice` show.)

- The middle line exists only when a rule can refuse the removal ("a
  redeemed coupon is kept"). The rule is a method of the aggregate that
  raises an exception of its own (named after the rule, a
  `RuntimeException` next to the not-found one, even where the model's
  other checks raise `InvalidValueException`: the caller must be able
  to tell it from an invalid value) and changes nothing, with a unit
  test in the aggregate's test class that calls it in both states. When nothing can refuse, leave the line out;
  do not add an empty method.
- The use case is named with the user's verb (`DeleteCoupon`,
  `WithdrawCoupon`) and returns nothing.
- If the business keeps the thing and only marks it (cancelled,
  archived, withdrawn but still listed), that is a command that changes
  state, not a removal. When the sentence could mean either, ask.
- Look in the migrations for tables that refer to the aggregate's table.
  Rows the aggregate owns (declared with `on delete cascade`, or mapped
  as a collection of the entity) go with it. A foreign key from another
  table without a cascade makes the database refuse the removal: tell
  the user before writing, and let them choose between a rule in the
  aggregate and a change of the schema (`generate-migration`).
- A removal records no domain event here. If others must know that the
  thing is gone, say that this is not built and name
  `generate-domain-event` for the event itself.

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
- Saving an object whose id already exists overwrites the stored one,
  except where the model class is the entity and has a `@Version` field:
  there it fails on the primary key.
  With a natural key, neither this check nor what follows closes the
  gap: see *A natural key* below.
- A finder added for this is covered in the repository's integration
  test, with a row that matches and one that does not.
- Two requests can pass this check at the same time. Only a `unique`
  constraint closes that gap. If the table has none, tell the user and
  offer `generate-migration` before this use case; without the
  constraint, leave out what follows and say that the gap stays.

**When the constraint refuses.** The second of two simultaneous requests
passes the check and fails when its row is written, with a
`DataIntegrityViolationException` that nothing maps: a `500` with
`rest-api`. It must get the exception of the check instead. Save like
this, in the class the base section names:

```java
try {
    coupons.saveAndFlush(coupon);
} catch (DataIntegrityViolationException exception) {
    if (exception.getCause() instanceof ConstraintViolationException violation
            && "coupon_code_key".equals(violation.getConstraintName())) {
        throw new CouponAlreadyExistsException(coupon.getCode());
    }
    throw exception;
}
```

`DataIntegrityViolationException` is in `org.springframework.dao` and
`ConstraintViolationException` in `org.hibernate.exception` (not the one
of `jakarta.validation`).

- `saveAndFlush`, not `save`: `save` leaves the statement for the
  commit, after the method has returned, where this `catch` never sees
  it.
- Compare the name. Every broken constraint raises the same exception,
  and the others are errors that must stay errors. The name is in the
  migration; a `unique` written without one is `<table>_<column>_key`.
  Hibernate takes it from
  PostgreSQL's message, so the server must send its messages in English
  (`lc_messages`), as the container does; in another language the name
  is `null` and the exception is not translated.
- Raise the exception and nothing else. PostgreSQL refuses every later
  statement of that transaction, and Spring rolls it back even if a
  caller catches the exception: there is nothing to read, retry or save
  in it. If the exception of the check says which row is in the way (its
  id), here that value is `null`, and the comment of the exception says
  so.
- Keep the check. It answers the ordinary duplicate without a failed
  statement, which Hibernate logs as a `WARN`.
- Where the model is the JPA entity, a use case that changes the value
  of a loaded object (a rename) runs the check **before** changing it,
  with the new value normalised as the model does: the query writes
  pending changes first, outside the `try`. If the model normalises in
  private, move that line to a public static method of the model
  (`Coupon.normalizedCode(code)`) that both call, and show the diff. The
  check leaves out the object itself (`existsByCodeAndIdNot`).

Its test is the `<Name>ConcurrencyIntegrationTest` of section 2 (*A
command that creates unless the thing exists*), in which one of the two
calls is refused:

```java
Callable<Boolean> call = () -> {
    start.await(10, TimeUnit.SECONDS);
    try {
        issueCoupon.issue(command);
        return true;
    } catch (CouponAlreadyExistsException exception) {
        return false;
    }
};

var first = executor.submit(call);
var second = executor.submit(call);

assertThat(List.of(first.get(30, TimeUnit.SECONDS), second.get(30, TimeUnit.SECONDS)))
        .containsExactlyInAnyOrder(true, false);
```

Each round uses a value of its own, and the test deletes its rows by it.
A creation and a rename each need this test; that of a rename gives two
stored rows the same new value, and deletes both. The refused rows leave
`WARN` lines of `org.hibernate.orm.jdbc.error` in the build, which are
expected: two for a refused creation, four for a refused rename, because
Hibernate tries the failed update again by itself and PostgreSQL answers
`current transaction is aborted`.

**A natural key** (the code is the id). `saveAndFlush` reads the row
before writing it, so if the other request commits just after the check
nothing fails: the second one overwrites what the first one stored, and
both succeed. Where the model class is the entity and has a `@Version`,
the second one fails on the primary key instead, whose name the `try`
above does not compare. In both cases use the statement of *Create
unless it exists* instead of the check and the `try`, and raise the
exception when it stored nothing:

```java
if (!coupons.saveIfAbsent(coupon)) {
    throw new CouponAlreadyExistsException(coupon.code());
}
```

(`coupons.insertIfAbsent(…) == 0` where the repository is a Spring Data
interface.) In the concurrency test give the two calls different data,
and assert that the stored data is that of the call that succeeded, its
child rows included.

**Create unless it exists.** When the user wants a repeat to change
nothing instead of failing (a reaction to an event that may arrive
twice: "when an order is placed, request its payment unless it has
one"), the use case does **not** check and then save. Two deliveries at
the same moment both pass the check and the second insert breaks the
key: that delivery fails with a `DataIntegrityViolationException`. The
repository gets a method that inserts the row unless it is there, in
one statement, and the use case is that one call:

```java
coupons.saveIfAbsent(Coupon.issue(command.couponId(), command.code(), command.discount(), command.expiresAt(),
        clock.instant()));
```

- The statement is `insert … on conflict (<key>) do nothing`. The
  database decides, so two calls at the same moment store one row: the
  second waits for the first transaction to end and then inserts nothing.
  Neither fails, unless the table has another `unique` that the same
  object breaks too (below).
- `<key>` is what "it exists" means: the columns of the primary key, or
  of a `unique` constraint (one payment per order: `order_id`). If the
  table has no such constraint PostgreSQL refuses the statement ("there
  is no unique or exclusion constraint matching the ON CONFLICT
  specification"): tell the user and name `generate-migration`.
  If the key is a unique index over some rows only, the same error comes
  until the statement repeats the condition of the index, with its values
  written out: `on conflict (code) where redeemed_at is null do nothing`.
  Built on `hexagonal` and `vertical-slice` without `cqrs`, on `layered`
  with it and in a vertical-slice module, with a condition `is null`.
  The in-memory fake follows the same condition, as `generate-migration`
  says (*Replace a `unique` by one that holds only for some rows*).
- It covers `<key>` only. Another `unique` of the table still raises a
  `DataIntegrityViolationException`; the `try` of *When the constraint
  refuses*, around this call, translates it. One of two calls at the same
  moment with the **same** object can be refused too, because it may reach
  the other `unique` before it sees the row of the other call. Called
  again, in a new transaction, it finds the row and stores nothing.
- The method returns whether it stored the row. The use case returns
  nothing by default, and so does its inbound port (the refusal of a
  natural key that exists raises its exception instead).
- The model still builds the object first, so its rules run on every
  call, also on a repeat. A rule that depends on the time (a coupon
  must expire in the future) can then refuse a repeat that arrives
  late, although the thing is stored; tell the user when the factory
  has one.
- Do not write it through `save`: the adapter's `save` reads the row
  and then writes it, which is the same gap in another place.
- If the aggregate records a domain event, publish it only when the
  method says that it stored the row. A repeat builds the object again,
  with its event, and would announce it twice:

  ```java
  if (coupons.saveIfAbsent(coupon)) {
      events.publish(coupon.pullEvents());
  }
  ```

- Where the method goes is in the section of the base. With a `@Version`
  field the statement stays as it is: the default of the column fills it.
- **Child rows** (the lines of an order) are written after the
  statement, in the same transaction, and only by the call that stored
  the row. The other call waited for that transaction to end, so the
  aggregate has the children of one call. How they are written is in the
  section of the base. A `unique` of their table is checked at the
  commit, where no `try` sees it: check it before the statement, as
  *Rules about the whole set* says.
- Its tests are the ones the section of the base lists: a repeat that
  changes nothing, and one that makes two calls at the same moment
  against the container database (section 2, *A command that creates
  unless the thing exists*). That last test fails on a use case that
  checks and then saves.

**A query** reads and maps. It never calls a method that changes state.
One that returns a list returns it in a stated order (by name, the most
recent first), carried by the finder it calls, and every element it
holds, unless the user asks for pages. An empty result is an empty list,
never an error.

**A list in pages**, only when the user asks for it. The query takes its
filters, `int page` (from 0) and `int size`, and returns a `List`: a page
with fewer elements than `size` is the last one. `Pageable` and `Page` are
Spring Data types, which the architecture rules keep out of the services
and of the application ring, so the finder takes plain numbers. For what
is stored through a JPA entity it is a method of the Spring Data
repository, on every base:

```java
/**
 * One page of the coupons, by expiry and then by id. A filter that is null is not applied.
 */
@Query("""
        select c from Coupon c
        where (:percentOff is null or c.discount.percent = :percentOff)
        order by c.expiresAt, c.id
        limit :limit offset :offset
        """)
List<Coupon> findPage(Integer percentOff, int limit, long offset);
```

The listing is for the bases where the model is the entity. In
`hexagonal` it reads `CouponEntity` and its own field, `c.percentOff`.
A projection of `add-projections` has no entity, because its adapter uses
`JdbcClient`: a list of one in pages is not built. Say so and stop.

- **The order ends with the id**, whatever comes first. Without it, rows
  with the same value have no order of their own, and one of them can
  appear in two pages while another appears in none.
- The offset is `(long) page * size`, so that the product does not wrap
  around. Hibernate still refuses an offset above 2147483647 ("Error
  coercing value"): the maximums of `page` and `size` keep it below.
- **An optional filter** is a parameter of a wrapper type, `null` when the
  caller does not give it, and says so in the comment of the port or the
  method. Do not use a derived query for it: `findByPercentOff(null)`
  looks for rows without a value. PostgreSQL cannot tell the type of an
  `Instant` or a `LocalDate` in `:from is null` ("could not determine data
  type of parameter"): write `(cast(:from as Instant) is null or
  c.expiresAt >= :from)`, or `as LocalDate`. A text inside `like`, `lower`
  or `concat` needs the cast there:
  `like concat('%', cast(:name as String), '%')`. Enums, booleans,
  numbers, a `uuid` and a text compared with `=` needed none.
- The defaults and the maximums of `page` and `size` belong to the caller:
  `generate-endpoint` writes them in the contract.
- Its test stores several rows with the **same** value in the first column
  of the order, reads every page and asserts the whole sequence, tied rows
  by id. PostgreSQL orders a `uuid` as its text and `java.util.UUID` does
  not, so sort the expected ones by `toString()`. Another test gives each
  filter alone, and both none and all of them.

**A finder without an index.** When the use case adds a finder, look in
the migrations for an index, a `unique` or a primary key that starts with
the column it filters by. If the table will grow and there is none (the id
of another aggregate, a status with a date; PostgreSQL does not index a
foreign key by itself), tell the user and offer `generate-migration` for
the index.

**Time.** A use case that needs the current time takes a
`java.time.Clock` in its constructor and passes `clock.instant()` to the
model (`LocalDate.now(clock)` when the model's rule is about days). Tests use `Clock.fixed(…)`.

**Not found.** Loading by id something that does not exist raises
`<Aggregate>NotFoundException`, a `RuntimeException` whose message names
the id. Create it if it does not exist, where the base section says.
With the `rest-api` add-on, check the project's `ProblemDetailsHandler`:
if it has no method for an exception this use case can raise (the
not-found one, or a rule of the aggregate), tell the user that
`generate-endpoint` maps it when the use case is exposed, or adds it to
the operation if it already is.

**One aggregate.** A command saves one aggregate. See rule 4 of
[domain.md](domain.md). Checking first that another aggregate exists
(the order a refund is for) is reading, and belongs in the use case:
load it through its repository and raise its not-found exception. "Expire
every pending order" is a command for one order and a query for the ids,
which a job calls (`add-scheduled-jobs`): in a single transaction, one
order that fails would undo all the others.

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
case generates that id (`CouponId.newId()`). When the caller needs more
(*What a command returns*, section 1), the result is a record next to the
port, in domain types, and the test of the use case asserts it. This ring
has no logger, so this is also how a listener or a job gets what it logs:

```java
package <inbound ports>.command;

import java.time.Instant;

/**
 * What {@link RedeemCouponUseCase} did.
 */
public record RedeemedCoupon(CouponId couponId, Instant redeemedAt) {
}
```

The command's fields are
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

**A rule about the whole set.** The use case only checks. The `try` of
section 1 goes in the persistence adapter's `save`, around
`coupons.saveAndFlush(entity)`: the application ring knows neither
Spring nor Hibernate. The comment of `save` in the port says which
exception it raises and when. The fake does not imitate it, so that the
test of the use case fails if the check is missing. For a natural key,
use the statement of section 1 instead of the `try`. Add a test to the
adapter's persistence test, with the refused `save` as its last
statement on the database:

```java
@Test
void refusesASecondCouponWithTheSameCode() {
    coupons.save(Coupon.issue(CouponId.newId(), "WELCOME", new Discount(10), NOW.plus(Duration.ofDays(7)), NOW));
    var second = Coupon.issue(CouponId.newId(), "WELCOME", new Discount(50), NOW.plus(Duration.ofDays(7)), NOW);

    assertThatThrownBy(() -> coupons.save(second)).isInstanceOf(CouponAlreadyExistsException.class);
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

With `saveIfAbsent`, only if it returned `true` (*Create unless it
exists*, section 1). Do not introduce events here; that is
`generate-domain-event`.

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
        coupons.put(coupon.id(), copy(coupon));
    }

    @Override
    public Optional<Coupon> findById(CouponId id) {
        return Optional.ofNullable(coupons.get(id)).map(InMemoryCouponRepository::copy);
    }

    private static Coupon copy(Coupon coupon) {
        return Coupon.restore(coupon.id(), coupon.code(), coupon.discount(), coupon.expiresAt(), coupon.redeemedAt());
    }
}
```

It keeps and returns copies, as a database does. With the same instance,
the test of a command that forgets to save would pass. A test that
changes an object after saving it saves it again.

Leave a fake the project already has as it is, and name it in the
summary if it returns what it was given: tests may rely on that. When
the model has no `restore` that takes its stored state (an event-sourced
aggregate, an adopted class), a new fake keeps the instance.

A fake implements every method of the port with real behaviour (a finder
filters the map by the same condition its name states, and returns
copies), and may offer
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

### A command that removes

The port, the input record and the class are those of any command:

```java
package <use cases>.command;

/**
 * Deletes a coupon that exists.
 */
public class DeleteCouponService implements DeleteCouponUseCase {

    private final CouponRepository coupons;

    public DeleteCouponService(CouponRepository coupons) {
        this.coupons = coupons;
    }

    @Override
    public void delete(DeleteCouponCommand command) {
        var coupon = coupons.findById(command.couponId())
                .orElseThrow(() -> new CouponNotFoundException(command.couponId()));
        coupons.delete(coupon.id());
    }
}
```

with `void delete(DeleteCouponCommand command)` in `DeleteCouponUseCase`
and `record DeleteCouponCommand(CouponId couponId)`. It is registered
with `readWrite`, like every command. It takes the repository and
nothing else: no clock, and no port that publishes events even when the
other commands of the aggregate take one, because a removal records
none.

If the repository port cannot remove yet, add the method everywhere the
port is implemented, in the same change:

| Where | What |
|---|---|
| The repository port | `void delete(CouponId id);` |
| The persistence adapter | `coupons.deleteById(id.value());` on the Spring Data repository, in a `public void delete(CouponId id)` |
| The in-memory fake | `coupons.remove(id);` |
| The adapter's persistence test | The test below |

```java
@Test
void deletesACoupon() {
    var coupon = newCoupon();
    coupons.save(coupon);
    entityManager.flush();
    entityManager.clear();

    coupons.delete(coupon.id());
    entityManager.flush();
    entityManager.clear();

    assertThat(coupons.findById(coupon.id())).isEmpty();
}
```

`entityManager` is a `TestEntityManager`
(`org.springframework.boot.jpa.test.autoconfigure.TestEntityManager`)
injected with `@Autowired`; add the field if the test class has none.
Build the aggregate the way the other tests of that class do.
Flushing and clearing makes the test delete a stored row and read the
table again, instead of asking the persistence context.

The test of the use case has the same two cases as any command, with
`coupons` an `InMemoryCouponRepository` and
`service = new DeleteCouponService(coupons)`:

```java
@Test
void deletesAnExistingCoupon() {
    var coupon = Coupon.issue(CouponId.newId(), "WELCOME", new Discount(10),
            Instant.parse("2026-01-17T10:00:00Z"), Instant.parse("2026-01-10T10:00:00Z"));
    coupons.save(coupon);

    service.delete(new DeleteCouponCommand(coupon.id()));

    assertThat(coupons.findById(coupon.id())).isEmpty();
}

@Test
void failsForAnUnknownCoupon() {
    assertThatThrownBy(() -> service.delete(new DeleteCouponCommand(CouponId.newId())))
            .isInstanceOf(CouponNotFoundException.class);
}
```

### A command that creates unless the thing exists

See *Create unless it exists* in section 1. The port, the input record
and the registration (`readWrite`) are those of any command.
`RegisterCoupon` stores a coupon whose id was decided elsewhere (the
event that announces it carries it), and a repeat changes nothing:

```java
package <use cases>.command;

import java.time.Clock;

/**
 * Stores a coupon announced from outside unless it is already stored.
 */
public class RegisterCouponService implements RegisterCouponUseCase {

    private final CouponRepository coupons;
    private final Clock clock;

    public RegisterCouponService(CouponRepository coupons, Clock clock) {
        this.coupons = coupons;
        this.clock = clock;
    }

    @Override
    public void register(RegisterCouponCommand command) {
        coupons.saveIfAbsent(Coupon.issue(command.couponId(), command.code(), command.discount(),
                command.expiresAt(), clock.instant()));
    }
}
```

with `void register(RegisterCouponCommand command)` in
`RegisterCouponUseCase` and
`record RegisterCouponCommand(CouponId couponId, String code, Discount discount, Instant expiresAt)`.

Add the method everywhere the repository port is implemented, in the
same change:

| Where | What |
|---|---|
| The repository port | `boolean saveIfAbsent(Coupon coupon);`, with the comment below |
| The Spring Data repository | The `insertIfAbsent` below |
| The persistence adapter | The `saveIfAbsent` below |
| The in-memory fake | `return coupons.putIfAbsent(coupon.id(), copy(coupon)) == null;` (`coupon` itself if the fake makes no copies) |
| The adapter's persistence test | The test below |

```java
/**
 * Stores the coupon unless one with its id is already stored, and says whether it stored it. Two calls at the same
 * time for the same id store one coupon. One of them can be refused over the code; called again, it stores nothing.
 */
boolean saveIfAbsent(Coupon coupon);
```

The code of a coupon is `unique` too. In a table without another
`unique`, the comment ends in "store one coupon and neither fails". The
`<Name>ConcurrencyIntegrationTest` below is written for a table like that
one: where the same object breaks another `unique` too, one of its two
calls may fail.

```java
interface CouponJpaRepository extends JpaRepository<CouponEntity, UUID> {

    /**
     * Inserts the row unless one with that id is there, in one statement, and returns how many rows it inserted.
     */
    @Modifying
    @Query(value = """
            insert into coupon (id, code, percent_off, expires_at)
            values (:id, :code, :percentOff, :expiresAt)
            on conflict (id) do nothing
            """, nativeQuery = true)
    int insertIfAbsent(UUID id, String code, int percentOff, Instant expiresAt);
}
```

```java
@Override
public boolean saveIfAbsent(Coupon coupon) {
    return coupons.insertIfAbsent(coupon.id().value(), coupon.code(), coupon.discount().percent(),
            coupon.expiresAt()) == 1;
}
```

`Modifying` and `Query` are in `org.springframework.data.jpa.repository`.

- The statement names the table and the columns as the migration does,
  and has one parameter for each column a new object has a value for. A
  column that is always null in a new object (`redeemed_at`) is left
  out. One that may be null is passed as it is, in a parameter of a
  wrapper type (`Integer`, not `int`); the persistence test then stores
  one object with the value and one without. No cast was needed for text,
  numbers, booleans, dates, instants or a `uuid` with the versions of
  [java/versions.md](java/versions.md); a `jsonb` column needs one. If
  PostgreSQL refuses the type of a parameter, write
  `cast(:code as varchar)`, with the type of the column.
- The adapter unwraps what the entity would: the value of an id or a
  value object, `name()` for an enum stored as text. An `Instant` is
  passed as it is.
- When the key is not the id (`on conflict (order_id)`), the use case
  generates the id as any creation does (`CouponId.newId()`), and a
  repeat builds an object that is not stored. The fake is keyed by the
  key, or looks for it before it stores:
  `coupons.values().stream().noneMatch(…)`, then `put`. The tests give
  the second object the key of the first and assert on what the first
  call stored, through a finder of the port or the fake's own accessor.
- The row is written by the statement, not through the entity. Reading
  it afterwards (`findById`) loads it from the table.
- If the aggregate never changes and nothing calls the port's `save` any
  more, tell the user and offer to take it out of the port: left there,
  it is a way to overwrite what is stored.
- When the coupon records an event, the class also takes the port that
  publishes them, and publishes inside the `if` of section 1. With a key
  that is not the id, the event of the repeat would even carry an id that
  nobody stored.

**With child rows** the statement stores the row of the root and the
adapter's own `save` does the rest: it reads that row and adds the
children to it, in the same transaction. For an `Order` with lines:

```java
@Override
public boolean saveIfAbsent(Order order) {
    // one value for each column a new order has, the required ones at least
    if (orders.insertIfAbsent(order.id().value(), order.customerId().value(), order.placedAt()) == 0) {
        return false;
    }
    // the row is there now: this adds the lines
    save(order);
    return true;
}
```

- This needs a `save` that looks the entity up by id and fills it, as
  `generate-aggregate` writes it. One that builds a new entity every time
  fails on the primary key when the entity has a `@Version`: write the
  children as section 3 does.
- With a `@Version`, the aggregate starts at version 1 instead of 0. No
  code depends on that.
- If `save` is taken out of the port, the adapter keeps it as a private
  method.

**Tests.** In the test of the use case, a repeat that changes nothing:

```java
@Test
void keepsTheStoredCouponWhenTheSameOneArrivesAgain() {
    var couponId = CouponId.newId();
    var expiresAt = clock.instant().plus(Duration.ofDays(7));

    service.register(new RegisterCouponCommand(couponId, "WELCOME", new Discount(10), expiresAt));
    service.register(new RegisterCouponCommand(couponId, "OTHER", new Discount(50), expiresAt));

    assertThat(coupons.findById(couponId)).get().extracting(Coupon::code).isEqualTo("WELCOME");
}
```

In the adapter's persistence test, the method itself. Build the
aggregates the way the other tests of that class do, the second with
the key of the first and another value:

```java
@Test
void storesACouponOnlyWhenItIsNotStoredYet() {
    var first = Coupon.issue(CouponId.newId(), "WELCOME", new Discount(10), NOW.plus(Duration.ofDays(7)), NOW);
    var second = Coupon.issue(first.id(), "OTHER", new Discount(50), NOW.plus(Duration.ofDays(7)), NOW);

    assertThat(coupons.saveIfAbsent(first)).isTrue();
    assertThat(coupons.saveIfAbsent(second)).isFalse();

    assertThat(coupons.findById(first.id())).get().usingRecursiveComparison().isEqualTo(first);
}
```

With child rows, give the second object other children, and flush and
clear the entity manager before the last assertion (as in *A command that
removes*): without that it reads back the entity `save` has just filled.

And `<Name>ConcurrencyIntegrationTest`, in the base package of the test
sources (in a module, where section 5 says). It makes two calls for the same key at the same moment through
the inbound port, each in its own transaction, twenty times over:

```java
package <base package>;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * Two requests to register the same coupon at the same moment, each in its own transaction, as two deliveries of
 * one event would run them.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class RegisterCouponConcurrencyIntegrationTest {

    private static final int ROUNDS = 20;

    @Autowired
    RegisterCouponUseCase registerCoupon;

    @Autowired
    JdbcClient jdbc;

    private final List<UUID> couponIds = new ArrayList<>();

    @AfterEach
    void deleteTheCoupons() {
        couponIds.forEach(id -> jdbc.sql("delete from coupon where id = ?").param(id).update());
    }

    @Test
    void storesOneCouponWhenTheSameOneArrivesTwiceAtTheSameTime() throws Exception {
        try (var executor = Executors.newFixedThreadPool(2)) {
            for (int round = 0; round < ROUNDS; round++) {
                var couponId = UUID.randomUUID();
                couponIds.add(couponId);
                var command = new RegisterCouponCommand(new CouponId(couponId), "WELCOME", new Discount(10),
                        Instant.now().plus(Duration.ofDays(7)));
                var start = new CyclicBarrier(2);
                Callable<Void> call = () -> {
                    start.await(10, TimeUnit.SECONDS);
                    registerCoupon.register(command);
                    return null;
                };

                var first = executor.submit(call);
                var second = executor.submit(call);

                // get() rethrows what a call threw: neither may fail
                first.get(30, TimeUnit.SECONDS);
                second.get(30, TimeUnit.SECONDS);
                assertThat(jdbc.sql("select count(*) from coupon where id = ?").param(couponId)
                        .query(Long.class).single()).isEqualTo(1);
            }
        }
    }
}
```

- The barrier lets both calls go at once. With a use case that checks
  and then saves, one of the two calls fails with a
  `DataIntegrityViolationException` and the test fails with it.
- The test commits, unlike the persistence tests: it deletes the rows
  it stored, so that tests sharing its application context find the
  table as they expect it.
- Assert through an inbound port that reads the thing when the project
  has one; otherwise count the rows, as here.
- With child rows, the two calls carry different children, and the ones
  stored are exactly those of one call:

  ```java
  assertThat(jdbc.sql("select sku from order_line where order_id = ? order by position").param(orderId)
          .query(String.class).list()).isIn(List.of("A-1", "A-2"), List.of("B-1", "B-2", "B-3"));
  ```

- When it publishes an event, the test of the repeat asserts that the
  recording fake holds one, and this one counts the rows of the outbox
  next to those of the coupon, and deletes them too:

  ```java
  assertThat(jdbc.sql("select count(*) from outbox_event where subject = ?").param(couponId.toString())
          .query(Long.class).single()).isEqualTo(1);
  ```

  With a key that is not the id, the subject is another in each call:
  check that each round adds one row to the whole table. With such a key,
  this is the only test that was run.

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
decides what "missing" means.

Its test passes the read port as a lambda or a small map; no shared fake
is needed while the port has one method:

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
aggregate through the repository port and reads its view, with
`entityManager.flush()` and `entityManager.clear()` between the two (a
`TestEntityManager`, as in *A command that removes*), so that the
view is read from the table.

**A query that returns a list** (`FindCouponsByDiscount`) has the same
four pieces. The port returns a `List` of the view and takes what
narrows the list as plain arguments:

```java
package <inbound ports>.query;

import java.util.List;

/**
 * Answers with the coupons that give one discount, by code.
 */
public interface FindCouponsByDiscountQuery {

    List<CouponView> find(int percentOff);
}
```

The read port gains a finder whose name says what it returns, and its
adapter implements it with a derived query of the Spring Data
repository that carries the order:

```java
// in CouponViews
List<CouponView> findByPercentOff(int percentOff);

// in CouponJpaRepository
List<CouponEntity> findByPercentOffOrderByCodeAsc(int percentOff);

// in CouponViewsAdapter
@Override
public List<CouponView> findByPercentOff(int percentOff) {
    return coupons.findByPercentOffOrderByCodeAsc(percentOff).stream().map(CouponViewsAdapter::toView).toList();
}
```

A query without arguments (`ListCoupons`, `List<CouponView> list()`)
calls a finder without a condition, `findAllByOrderByCodeAsc()`. That
variant was not built with `cqrs`, where the list built takes an
argument; it was built without `cqrs`, as said below.

The class passes the call on, as `GetCouponService` does:

```java
@Override
public List<CouponView> find(int percentOff) {
    return views.findByPercentOff(percentOff);
}
```

A read port with a second method can no longer be written as a lambda.
Give it a fake next to the others, and change the tests that passed a
lambda to use it (show the diff):

```java
package <base package>.application;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Fake of {@link CouponViews} for use case tests.
 */
public class InMemoryCouponViews implements CouponViews {

    private final List<CouponView> views = new ArrayList<>();

    public void add(CouponView view) {
        views.add(view);
    }

    @Override
    public Optional<CouponView> findById(UUID couponId) {
        return views.stream().filter(view -> view.id().equals(couponId)).findFirst();
    }

    @Override
    public List<CouponView> findByPercentOff(int percentOff) {
        return views.stream().filter(view -> view.percentOff() == percentOff)
                .sorted(Comparator.comparing(CouponView::code))
                .toList();
    }
}
```

```java
class FindCouponsByDiscountServiceTest {

    private final InMemoryCouponViews views = new InMemoryCouponViews();
    private final FindCouponsByDiscountService service = new FindCouponsByDiscountService(views);

    @Test
    void returnsTheCouponsWithThatDiscountFromTheReadPort() {
        var welcome = new CouponView(UUID.randomUUID(), "WELCOME", 10, Instant.parse("2026-01-17T10:00:00Z"), false);
        var autumn = new CouponView(UUID.randomUUID(), "AUTUMN", 10, Instant.parse("2026-01-17T10:00:00Z"), false);
        views.add(welcome);
        views.add(autumn);
        views.add(new CouponView(UUID.randomUUID(), "SUMMER", 25, Instant.parse("2026-01-17T10:00:00Z"), false));

        assertThat(service.find(10)).containsExactly(autumn, welcome);
        assertThat(service.find(50)).isEmpty();
    }
}
```

In the persistence test, save aggregates that match and one that does
not, flush and clear the entity manager, and assert the ids of the
views in their order
(`.extracting(CouponView::id).containsExactly(…)`).

**In pages** (section 1), the same four pieces carry the two numbers, and
the adapter turns them into a limit and an offset. The port and the read
port have JDK types only, so a missing filter is `null` there too:

```java
// in FindCouponsQuery
List<CouponView> find(Integer percentOff, int page, int size);

// in CouponViews
List<CouponView> findPage(Integer percentOff, int page, int size);

// in CouponViewsAdapter
@Override
public List<CouponView> findPage(Integer percentOff, int page, int size) {
    return coupons.findPage(percentOff, size, (long) page * size).stream().map(CouponViewsAdapter::toView).toList();
}
```

`findPage` of `CouponJpaRepository` is the one of section 1, on
`CouponEntity`. The fake filters, sorts, and then does
`.skip((long) page * size).limit(size)`. The test of the pages is in the
persistence test.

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

A list without arguments (`ListCouponsUseCase`, `List<Coupon> list()`)
returns the aggregates too, from a finder without arguments of the
repository port, whose comment says the order. The adapter implements it
with `findAllByOrderByCodeAsc()` of the Spring Data repository and maps
each entity to the aggregate, as `findById` does; the fake sorts and
returns copies. The use case has a test of the order and one of the empty
list, and the persistence test checks the order again, against the
database.

What the list cannot do without is an argument of the port and of the
finder, in the domain's type (`CouponStatus`, not its name as a
`String`). For a list by status:

```java
// in FindCouponsByStatusUseCase
List<Coupon> find(CouponStatus status);

// in CouponRepository, with a comment that says the order
List<Coupon> findByStatus(CouponStatus status);

// in CouponJpaRepository
List<CouponEntity> findByStatusOrderByCodeAsc(CouponStatus status);
```

The test of the use case and the persistence test each store one coupon
that does not match.

In pages (section 1), the finder of the repository port takes the page
and the size, and the adapter turns them into a limit and an offset. The
optional filters were run with plain types (a text and a `LocalDate`):

```java
// in FindCouponsUseCase, with a comment that says that a filter that is null is not applied
List<Coupon> find(Integer percentOff, int page, int size);

// in CouponRepository, with the same comment and the order
List<Coupon> findPage(Integer percentOff, int page, int size);

// in CouponPersistenceAdapter
@Override
public List<Coupon> findPage(Integer percentOff, int page, int size) {
    return coupons.findPage(percentOff, size, (long) page * size).stream()
            .map(CouponPersistenceAdapter::toDomain).toList();
}
```

`findPage` of `CouponJpaRepository` is the one of section 1, on
`CouponEntity`. The fake filters, sorts by the same column and then by
`coupon.id().value().toString()`, does
`.skip((long) page * size).limit(size)` and returns copies. The use case
has a test that asks for two pages and for one past the last; the tied
rows and each filter are tested in the persistence test, as section 1
says.

The query for the ids of a job returns `List<CouponId>` from a finder of
the repository port; `add-scheduled-jobs` shows it.

### Wiring

Follow [java/use-case-wiring.md](java/use-case-wiring.md): one bean in
`UseCaseConfiguration`, typed as the port, through
`UseCaseTransactions.readWrite` for a use case that changes state and
`readOnly` for one that only reads. That file also says what to do
without `persistence`, when a use case cannot be registered yet because
one of its ports has no adapter, and that one that calls another service
is not wrapped. Say in the summary which case applied.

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

    @Transactional
    public void delete(UUID id) {
        coupons.delete(get(id));
    }

    @Transactional(readOnly = true)
    public Coupon get(UUID id) {
        return coupons.findById(id).orElseThrow(() -> new CouponNotFoundException(id));
    }

    @Transactional(readOnly = true)
    public List<Coupon> list() {
        return coupons.findAllByOrderByCodeAsc();
    }
}
```

`List` is `java.util.List`.

- A method that changes state is `@Transactional`; one that only reads
  is `@Transactional(readOnly = true)`; one that calls another service
  is neither (section 1).
- **A setting** (how long, at most how many) is one more parameter of
  the constructor,
  `@Value("${<project prefix>.<setting>:<default>}") Duration longestValidity`,
  with the default also written in `application.yaml`. `Value` is in
  `org.springframework.beans.factory.annotation`. The `@DataJpaTest` of
  the service reads that file; a test that needs another value gives it
  with `@DataJpaTest(properties = "<project prefix>.<setting>=P2D")`.
  Built without `cqrs`.
- **A query** is a method that returns the model object, or a `List` of
  them (with `cqrs`, the view, which a private method of the query service
  builds from the object):
  `get(id)` for one, raising the not-found exception; `list()` or
  `find…(…)` for many. The finder that gives the list its order is a
  derived query added to the repository interface
  (`List<Coupon> findAllByOrderByCodeAsc();`); cover it through the
  service test. In pages, the method is `list(Integer percentOff, int page,
  int size)` and returns
  `coupons.findPage(percentOff, size, (long) page * size)`, with the
  `findPage` of section 1.
- **A removal** loads the object and hands it to the repository's
  `delete`, which every Spring Data repository already has. When the
  service has no `get`, load inline as the note below says. A rule that
  can refuse it is a method of the model class, called between the two.
- A loaded entity that is changed inside the transaction is saved when
  the transaction commits; `save` is needed only for a new object.
- A creation generates the id and returns what `save` returns:

  ```java
  @Transactional
  public Coupon issue(String code, int percentOff, Instant expiresAt) {
      return coupons.save(new Coupon(UUID.randomUUID(), code, new Discount(percentOff), expiresAt, clock.instant()));
  }
  ```

- **Create unless it exists** (section 1). The statement is a method of
  the repository interface, and the service builds the model object
  first, so that its rules run, and passes its values:

  ```java
  /**
   * Inserts the row unless one with that id is there, in one statement, and returns how many rows it inserted.
   */
  @Modifying
  @Query(value = """
          insert into coupon (id, code, percent_off, expires_at)
          values (:id, :code, :percentOff, :expiresAt)
          on conflict (id) do nothing
          """, nativeQuery = true)
  int insertIfAbsent(UUID id, String code, int percentOff, Instant expiresAt);
  ```

  ```java
  @Transactional
  public void register(UUID id, String code, int percentOff, Instant expiresAt) {
      var coupon = new Coupon(id, code, new Discount(percentOff), expiresAt, clock.instant());
      coupons.insertIfAbsent(coupon.getId(), coupon.getCode(), coupon.getDiscount().percent(),
              coupon.getExpiresAt());
  }
  ```

  `Modifying` and `Query` are in
  `org.springframework.data.jpa.repository`. The notes on the statement
  in section 2 (*A command that creates unless the thing exists*) apply.
  The method returns nothing: the object it built may not be the one
  stored. If it publishes an event, the call to the publisher goes in an
  `if (coupons.insertIfAbsent(…) == 1)`. That was run with the classes of
  the outbox copied by hand, without a broker.
- **Create unless it exists, with child rows.** One more statement of the
  repository interface inserts a child, and only the call that stored the
  root uses it. For an `Order` with lines, whose `@OrderColumn` counts
  from 0:

  ```java
  /**
   * Inserts one line of an order that {@link #insertIfAbsent} has just stored.
   */
  @Modifying
  @Query(value = """
          insert into order_line (order_id, position, sku, quantity)
          values (:orderId, :position, :sku, :quantity)
          """, nativeQuery = true)
  void insertLine(UUID orderId, int position, String sku, int quantity);
  ```

  ```java
  private boolean saveIfAbsent(Order order) {
      if (orders.insertIfAbsent(order.getId(), order.getCustomerId(), order.getPlacedAt()) == 0) {
          return false;
      }
      var lines = order.getLines();
      for (int position = 0; position < lines.size(); position++) {
          var line = lines.get(position);
          orders.insertLine(order.getId(), position, line.sku(), line.quantity());
      }
      return true;
  }
  ```

  Do not hand the object to `save` after the first statement. With a
  `@Version` field, which is null in a new object, Spring Data takes it
  for a new row, inserts it again and fails on the primary key.
- Other methods return the model object when the caller needs it, and
  nothing otherwise.
- If the method needs to load by id and the service has no method for
  that, load inline with `findById(…).orElseThrow(…)`; do not add a
  public `get` that nobody asked for.
- A rule-specific exception the service raises (a duplicate) goes in
  `exception`, like the not-found one.
- The `try` of section 1, for a duplicate that arrives at the same time,
  goes in the service, in a private method if a creation and a rename
  share it. A rename calls `saveAndFlush` too, although the object is
  loaded. For a natural key, the statement of section 1 instead. The
  concurrency test of section 1 goes in the base package of
  the test sources and calls the service.
- Arguments are plain values (ids, strings, numbers), not HTTP types:
  `dto` belongs to the controllers.
- `CouponNotFoundException` goes in `exception`.
- If the service takes a `Clock` and the project declares none, add a
  configuration class in `config`:

  ```java
  package <base package>.config;

  import java.time.Clock;
  import java.time.Duration;
  import org.springframework.context.annotation.Bean;
  import org.springframework.context.annotation.Configuration;

  /**
   * The clock the services read the time from, in microseconds, as PostgreSQL keeps it.
   */
  @Configuration(proxyBeanMethods = false)
  class ClockConfiguration {

      @Bean
      Clock clock() {
          return Clock.tick(Clock.systemUTC(), Duration.ofNanos(1_000));
      }
  }
  ```

**Test**, in the test package of the service. With `persistence` it runs the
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
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;

@DataJpaTest
@Import({DatabaseConfiguration.class, CouponService.class, CouponServiceTest.FixedClock.class})
class CouponServiceTest {

    private static final Instant NOW = Instant.now().truncatedTo(ChronoUnit.MICROS);

    @Autowired
    CouponService service;

    @Autowired
    CouponRepository coupons;

    @Autowired
    TestEntityManager entityManager;

    @Test
    void redeemsAnExistingCoupon() {
        var coupon = coupons.saveAndFlush(
                new Coupon(UUID.randomUUID(), "WELCOME", new Discount(10), NOW.plus(Duration.ofDays(7)), NOW));

        service.redeem(coupon.getId());
        entityManager.flush();
        entityManager.clear();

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

A removal and a query that returns a list are tested the same way. If
the service has no test class yet, create it with the annotations of the
listing above and only the fields, imports and tests the new use case
needs; the methods the service already had are not this run's to cover.

```java
@Test
void deletesAnExistingCoupon() {
    var coupon = coupons.saveAndFlush(
            new Coupon(UUID.randomUUID(), "WELCOME", new Discount(10), NOW.plus(Duration.ofDays(7)), NOW));

    service.delete(coupon.getId());
    entityManager.flush();
    entityManager.clear();

    assertThat(coupons.findById(coupon.getId())).isEmpty();
}

@Test
void failsToDeleteAnUnknownCoupon() {
    assertThatThrownBy(() -> service.delete(UUID.randomUUID())).isInstanceOf(CouponNotFoundException.class);
}

@Test
void listsTheCouponsByCode() {
    coupons.saveAndFlush(new Coupon(UUID.randomUUID(), "WELCOME", new Discount(10), NOW.plus(Duration.ofDays(7)), NOW));
    coupons.saveAndFlush(new Coupon(UUID.randomUUID(), "AUTUMN", new Discount(25), NOW.plus(Duration.ofDays(7)), NOW));

    assertThat(service.list()).extracting(Coupon::getCode).containsExactly("AUTUMN", "WELCOME");
}
```

The test of a list with an argument also saves a row that does not match
it, and there is one more for an argument that matches nothing.

`entityManager` is the `TestEntityManager` of the listing above,
described next. These tests have a database of their own and roll back,
so the tables are empty when a test starts and a list can be asserted
whole (unless a migration inserts rows: then assert on the rows the
test saved).

Inside that transaction `findById` returns the same object the service
just saved or changed, so asserting on it proves nothing about what was
written. To assert on what is stored (after a creation, or after a
method that returns nothing), inject a `TestEntityManager`
(`org.springframework.boot.jpa.test.autoconfigure.TestEntityManager`),
and call `entityManager.flush()` and `entityManager.clear()` between the
call and the assertion, so that the row is read back. Both are needed:
a change the service made to a loaded entity is written only at the
flush, and `clear()` alone would throw it away.

A method that creates unless the thing exists gets a test of the
successful path and a test of a repeat in this class, which read the
row back as just described (the repository method has no test of its
own):

```java
@Test
void keepsTheStoredCouponWhenTheSameOneIsRegisteredAgain() {
    var id = UUID.randomUUID();

    service.register(id, "WELCOME", 10, NOW.plus(Duration.ofDays(7)));
    service.register(id, "OTHER", 50, NOW.plus(Duration.ofDays(7)));
    entityManager.flush();
    entityManager.clear();

    assertThat(coupons.findById(id)).get().extracting(Coupon::getCode).isEqualTo("WELCOME");
}
```

and the `<Name>ConcurrencyIntegrationTest` of section 2 (*A command that
creates unless the thing exists*), in the base package of the test
sources, with the service in place of the inbound port
(`service.register(couponId, "WELCOME", 10, expiresAt)`). When the
service publishes an event, the publisher is a `@MockitoBean` in the
first test, which ends with
`then(events).should().registered(any(), any());`: it fails on a second
call.

Without `persistence` the service has no repository to call; write a
plain unit test that builds the service with `new`.

## 4. Base `vertical-slice`

A use case is a feature: a new package `<base package>.features.<feature>`,
where `<feature>` is the use case name in lowercase without separators
(`redeemcoupon`). Everything in it is package-private.

The exception is a job over many independent things
(`add-scheduled-jobs`), whose query for the ids and command for one id
both go in the feature of the job, named after it: as two features, the
job could not call them.

| Piece | Name |
|---|---|
| Handler | `<Feature>Handler`; with `cqrs`, `<Feature>CommandHandler` or `<Feature>QueryHandler` |
| Input | Plain values, or a record of the feature when they are several; with `cqrs`, that record is `<Feature>Command` |
| Result | A record named after what it holds (`RedeemedCoupon`); with `cqrs`, a query returns a `…View` record (the ids query of a job returns `List<UUID>`) |

A command returns nothing, or the id of what it created, unless its
caller needs more (*What a command returns*, section 1). In this listing
it does: the endpoint answers with the redemption.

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
  the feature, and returns a record of the feature, a `List` of them, or
  nothing; never the entity, which stays inside the transaction.
- A setting is one more parameter of the constructor of the handler,
  with `@Value`, as section 3 says for a service. Built without `cqrs`.
- A handler that changes state is `@Transactional`; one that only reads
  is `@Transactional(readOnly = true)`; one that calls another service
  is neither (section 1).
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
- The `try` of section 1, for a duplicate that arrives at the same time,
  goes in the handler, and the concurrency test in the feature's test
  package. For a natural key the repository has the `insertIfAbsent` of
  section 3.
- If the handler takes a `Clock` and the project declares none, add
  `ClockConfiguration` (shown in section 3) in
  `<base package>.shared.config`.
- A handler that changes nothing when the thing exists (*Create unless it
  exists*, section 1) calls repository methods like those of section 3,
  with child rows or without, and has the same two tests in the feature's
  test package. Only the one with child rows was run on this base.

**Test**, in the feature's test package, against the container database:

```java
@DataJpaTest
@Import({DatabaseConfiguration.class, RedeemCouponHandler.class, RedeemCouponHandlerTest.FixedClock.class})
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

**A query** is a feature like any other (`getcoupon`, `listcoupons`):
a read-only handler that maps the entity to the feature's own record.

```java
package <base package>.features.listcoupons;

import java.util.List;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Lists every coupon, by code.
 */
@Component
class ListCouponsHandler {

    private final CouponRepository coupons;

    ListCouponsHandler(CouponRepository coupons) {
        this.coupons = coupons;
    }

    @Transactional(readOnly = true)
    List<CouponLine> list() {
        return coupons.findAllByOrderByCodeAsc().stream()
                .map(coupon -> new CouponLine(coupon.getId(), coupon.getCode(), coupon.getDiscount().percent(),
                        coupon.getExpiresAt(), coupon.isRedeemed()))
                .toList();
    }
}
```

```java
package <base package>.features.listcoupons;

import java.time.Instant;
import java.util.UUID;

record CouponLine(UUID id, String code, int percentOff, Instant expiresAt, boolean redeemed) {
}
```

- The record belongs to this feature even when another feature has one
  with the same fields: features do not depend on each other. Give it a
  name of its own. With `cqrs` each ends in `View`: `CouponView` for the
  query that reads one, `CouponLineView` for this list.
- A handler that reads one thing returns its record and raises the
  not-found exception when there is none:

  ```java
  @Transactional(readOnly = true)
  CouponDetails get(UUID id) {
      return coupons.findById(id)
              .map(coupon -> new CouponDetails(coupon.getId(), coupon.getCode(), coupon.getDiscount().percent()))
              .orElseThrow(() -> new CouponNotFoundException(id));
  }
  ```

- A handler that reads one thing is tested like the one above: one test
  that saves a row and asserts the record returned, one for the
  not-found exception.
- The finder that gives a list its order is a derived query added to the
  repository interface (`List<Coupon> findAllByOrderByCodeAsc();`,
  with `java.util.List`). The handler's test covers it. In pages, the
  handler takes `(Integer percentOff, int page, int size)` and calls the
  `findPage` of section 1 with `(long) page * size` as the offset.
- Its test saves rows with `saveAndFlush` and asserts the records the
  handler returns, in order
  (`assertThat(handler.list()).containsExactly(new CouponLine(…), new CouponLine(…))`).
  These tests have a database of their own and roll back, so the tables
  are empty when a test starts, unless a migration inserts rows.

**A removal** is a feature whose handler returns nothing:

```java
package <base package>.features.deletecoupon;

import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Deletes a coupon that was never redeemed.
 */
@Component
class DeleteCouponHandler {

    private final CouponRepository coupons;

    DeleteCouponHandler(CouponRepository coupons) {
        this.coupons = coupons;
    }

    @Transactional
    void delete(UUID id) {
        var coupon = coupons.findById(id).orElseThrow(() -> new CouponNotFoundException(id));
        coupon.checkCanBeDeleted();
        coupons.delete(coupon);
    }
}
```

`checkCanBeDeleted` is the rule that can refuse, on the entity; leave
the line out when there is none. The exception it raises lives next to
the entity, in `shared.<concept>`, public:

```java
public void checkCanBeDeleted() {
    if (redeemedAt != null) {
        throw new CouponAlreadyRedeemedException(id);
    }
}
```

```java
@DataJpaTest
@Import({DatabaseConfiguration.class, DeleteCouponHandler.class})
class DeleteCouponHandlerTest {

    private static final Instant NOW = Instant.now().truncatedTo(ChronoUnit.MICROS);

    @Autowired
    DeleteCouponHandler handler;

    @Autowired
    CouponRepository coupons;

    @Autowired
    TestEntityManager entityManager;

    @Test
    void deletesAnExistingCoupon() {
        var coupon = coupons.saveAndFlush(
                new Coupon(UUID.randomUUID(), "WELCOME", new Discount(10), NOW.plus(Duration.ofDays(7)), NOW));

        handler.delete(coupon.getId());
        entityManager.flush();
        entityManager.clear();

        assertThat(coupons.findById(coupon.getId())).isEmpty();
    }

    @Test
    void keepsACouponThatWasRedeemed() {
        var coupon = new Coupon(UUID.randomUUID(), "WELCOME", new Discount(10), NOW.plus(Duration.ofDays(7)), NOW);
        coupon.redeem(NOW);
        coupons.saveAndFlush(coupon);

        assertThatThrownBy(() -> handler.delete(coupon.getId())).isInstanceOf(CouponAlreadyRedeemedException.class);
        entityManager.flush();
        entityManager.clear();

        assertThat(coupons.findById(coupon.getId())).isPresent();
    }

    @Test
    void failsForAnUnknownCoupon() {
        assertThatThrownBy(() -> handler.delete(UUID.randomUUID())).isInstanceOf(CouponNotFoundException.class);
    }
}
```

`TestEntityManager` is in
`org.springframework.boot.jpa.test.autoconfigure`.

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
  `<outbound adapters>.<other module>`. A value the other module refuses
  is a `500` for whoever called this one: check it before the call, or
  turn the refusal into an exception of this module.
- **A use case that other modules must call** is exposed by an interface
  in the module package, written with JDK types, and implemented where
  [java/layouts.md](java/layouts.md) says for the module's base (in a
  hexagonal module, an inbound adapter in `<inbound adapters>.api` that
  calls the inbound port). Add it only if the user asked for that.
- **Tests** import `DatabaseConfiguration`, or
  `TestcontainersConfiguration` in a `@SpringBootTest`, from the base
  package. A `<Name>ConcurrencyIntegrationTest` goes in the module's test
  package, and the table it reads and cleans has the module's prefix.

## 6. Build

```bash
./mvnw -B verify
```

Expected: the build passes with no new warnings (but those a concurrency
test expects, section 1), and the new tests, `ApplicationTests` and
`ArchitectureTest` pass.

With several use cases in one run, this build runs once, after the last.
After each one, run its tests and the architecture tests, for example:

```bash
./mvnw -B test -Dtest='RedeemCoupon*Test,CouponTest,CouponServiceTest,CouponPersistenceAdapterTest,ArchitectureTest'
```

Leave out the classes the project does not have.

If the application context fails to start with an unsatisfied
dependency on a port, a use case was registered before its port had an
adapter: see [java/use-case-wiring.md](java/use-case-wiring.md).

## Without Python

Only reading the manifest uses Python; follow [manifest.md](manifest.md)
to read it by hand.
