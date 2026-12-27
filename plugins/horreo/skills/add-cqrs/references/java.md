# CQRS for Java projects

No dependencies: CQRS here is a package structure, a few conventions and
architecture rules. Package layouts are in
[java/layouts.md](java/layouts.md).

`<base package>` is `project.base-package` from the manifest.

## Before you start

Run the build and make sure it passes:

```bash
./mvnw -B verify
```

## Conventions for every base

**Commands** change state.

- One command per intention, named as a verb: `PlaceOrder`,
  `CancelExpiredOrders`.
- Its input is a record named after it with a `Command` suffix, in the
  same package as its port or service.
- It goes through the domain model: load the aggregate, call its method,
  save it.
- It returns nothing, or only the id of what it created. When its caller
  needs to know what it did, it returns a small record of its own that
  says so, never the aggregate or a view.

**Queries** only read.

- Named as a question: `GetOrder`, `FindOrdersByCustomer`.
- They return **read models**: records shaped for the caller, named with a
  `View` suffix (`OrderView`), built from JDK types only. Never return an
  aggregate from a query.
- They may skip the domain and read the stored state directly through a
  read port. That is the point of the split: reads do not pay for the
  write model.
- They never change state, so with the `persistence` add-on they run in
  read-only transactions.

## Base `hexagonal`

Package names depend on the manifest's `naming`; use the table in
[java/layouts.md](java/layouts.md). Each role gets two sub-packages:

| Role | Command side | Query side |
|---|---|---|
| Inbound ports | `<inbound ports>.command` | `<inbound ports>.query` |
| Use cases | `<use cases>.command` | `<use cases>.query` |
| Outbound ports | `<outbound ports>` (unchanged) | `<outbound ports>.query` |

The outbound ports package keeps the ports of the command side (the
repositories of aggregates, the event publisher). Read ports, which
return views, go to its `query` sub-package.

Create a `package-info.java` in each new package. For
`ports-and-adapters` they read as follows; adapt the package names for
the other variants and keep the text:

```java
/**
 * Command ports: the operations that change the state of the service, one interface per command.
 *
 * <p>Each takes a command record and returns nothing, the id of what it created, or a small result of its own.
 */
package <base package>.application.port.in.command;
```

```java
/**
 * Query ports: the questions the service answers, one interface per query.
 *
 * <p>Each returns read models (records with a {@code View} suffix) built from JDK types only.
 */
package <base package>.application.port.in.query;
```

```java
/**
 * Command handlers: implementations of the command ports. They change state through the domain model.
 */
package <base package>.application.usecase.command;
```

```java
/**
 * Query handlers: implementations of the query ports. They may read views directly through the read ports,
 * without loading aggregates.
 */
package <base package>.application.usecase.query;
```

```java
/**
 * Read ports: what the query side needs from storage, returning views instead of aggregates.
 *
 * <p>Implemented by outbound adapters.
 */
package <base package>.application.port.out.query;
```

Then update the description of the parent packages (`port.in`,
`usecase`) to say that their content lives in the two sub-packages. Show
that change.

**Existing code.** Move each inbound port and its use case to the side
agreed with the user. The outbound ports stay where they are, except
those that only return views, which move to `<outbound ports>.query`.

**Example.** A command port and a query port:

```java
package <base package>.application.port.in.command;

public interface PlaceOrderUseCase {

    OrderId place(PlaceOrderCommand command);
}
```

```java
package <base package>.application.port.in.query;

public interface GetOrderQuery {

    Optional<OrderView> get(UUID orderId);
}
```

`OrderView` is a record in the same package, with JDK types only.

### Architecture rules for `hexagonal`

Append to `ArchitectureTest`. Add these constants next to the existing
ones, with the packages of the naming variant:

```java
private static final String COMMAND_SIDE_IN = "<inbound ports>.command..";
private static final String QUERY_SIDE_IN = "<inbound ports>.query..";
private static final String COMMAND_HANDLERS = "<use cases>.command..";
private static final String QUERY_HANDLERS = "<use cases>.query..";
```

```java
@ArchTest
static final ArchRule command_handlers_do_not_depend_on_the_query_side =
        noClasses().that().resideInAPackage(COMMAND_HANDLERS)
                .should().dependOnClassesThat().resideInAnyPackage(QUERY_SIDE_IN, QUERY_HANDLERS)
                .allowEmptyShould(true);

@ArchTest
static final ArchRule query_handlers_do_not_depend_on_the_command_side =
        noClasses().that().resideInAPackage(QUERY_HANDLERS)
                .should().dependOnClassesThat().resideInAnyPackage(COMMAND_SIDE_IN, COMMAND_HANDLERS)
                .allowEmptyShould(true);

@ArchTest
static final ArchRule query_ports_expose_only_views_and_jdk_types =
        classes().that().resideInAPackage(QUERY_SIDE_IN)
                .should().onlyDependOnClassesThat().resideInAnyPackage(QUERY_SIDE_IN, "java..")
                .allowEmptyShould(true);
```

## Base `layered`

| Side | Package |
|---|---|
| Command services | `<base package>.service.command` |
| Query services | `<base package>.service.query` |

Read models (`…View` records) live in `service.query` next to the
services that return them. A repository never takes or returns one: the
base's rule `layers_are_only_accessed_from_the_layer_above` fails, because
a repository does not depend on a service. A query that does not need the
whole model object uses a repository method that returns a record of
`repository` with only what it needs (`ProductRow`), and the query service
maps that record, or the model object, to the view.

Create a `package-info.java` in each:

```java
/**
 * Command services: operations that change state through the model, each in a read-write transaction.
 */
package <base package>.service.command;
```

```java
/**
 * Query services: operations that only read and return views ({@code …View} records), in read-only
 * transactions.
 */
package <base package>.service.query;
```

Move each existing service, or each method of it, to its side as agreed
with the user. A service with both kinds of method is split into two
classes; that is a change in existing code and needs confirmation.

### Architecture rules for `layered`

Append to `ArchitectureTest`, with these constants:

```java
private static final String COMMAND_SERVICES = "<base package>.service.command..";
private static final String QUERY_SERVICES = "<base package>.service.query..";
```

```java
@ArchTest
static final ArchRule command_services_do_not_depend_on_query_services =
        noClasses().that().resideInAPackage(COMMAND_SERVICES)
                .should().dependOnClassesThat().resideInAPackage(QUERY_SERVICES)
                .allowEmptyShould(true);

@ArchTest
static final ArchRule query_services_do_not_depend_on_command_services =
        noClasses().that().resideInAPackage(QUERY_SERVICES)
                .should().dependOnClassesThat().resideInAPackage(COMMAND_SERVICES)
                .allowEmptyShould(true);
```

## Base `vertical-slice`

A feature is already one use case, so nothing moves to another package.
The split is made visible, and enforced, in the name of each handler:

| Feature | Handler | Transaction (with `persistence`) |
|---|---|---|
| Command | `<Feature>CommandHandler` | `@Transactional` |
| Query | `<Feature>QueryHandler` | `@Transactional(readOnly = true)` |

- A command handler takes a `<Feature>Command` record, or a few plain
  arguments, and returns nothing, the id of what it created, or a small
  record that says what it did.
- A query handler returns a `…View` record of JDK types, declared in the
  feature. A repository of the same feature may return the view directly
  instead of loading entities. One in `shared.<concept>` may not return a
  view declared in a feature:
  `shared_code_does_not_depend_on_features` fails. It returns the entity,
  or a record of its own package, and the handler maps it to the view.
- A feature that used to answer a command with the changed data is
  split: the endpoint calls the command handler and builds its response
  from what the command returns, or a second query feature reads it.

Rename each existing handler as agreed with the user; that changes
existing code and needs confirmation.

### Architecture rules for `vertical-slice`

Append to `ArchitectureTest`:

```java
@ArchTest
static final ArchRule every_handler_is_a_command_or_a_query =
        classes().that().resideInAPackage(FEATURES).and().haveSimpleNameEndingWith("Handler")
                .should().haveSimpleNameEndingWith("CommandHandler")
                .orShould().haveSimpleNameEndingWith("QueryHandler")
                .allowEmptyShould(true);

@ArchTest
static final ArchRule query_handlers_do_not_change_state =
        noClasses().that().haveSimpleNameEndingWith("QueryHandler")
                .should().callMethodWhere(target(nameMatching("(save|delete|insert|update|remove).*")))
                .allowEmptyShould(true);
```

with
`import static com.tngtech.archunit.core.domain.JavaCall.Predicates.target;`
and
`import static com.tngtech.archunit.core.domain.properties.HasName.Predicates.nameMatching;`.
The second rule is a safety net by method name: it catches a query that
calls `save` or `delete` on a repository.

## Base `modular-monolith`

CQRS is applied module by module; a module with simple logic may stay
without it. Nothing is set up for the project.

For each module the add-on is applied to, follow the section of the
module's base above with `<base package>.<module>` in place of
`<base package>`, and append its rules to that module's
`ArchitectureTest`.

## Build

```bash
./mvnw -B verify
```

Expected: the build passes and the new rules run with the existing ones.

## Without Python

Only the manifest steps use Python; follow [manifest.md](manifest.md) to
validate and record the add-on by hand.
