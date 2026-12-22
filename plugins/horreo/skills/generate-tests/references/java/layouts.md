<!-- synced from shared/references/java/layouts.md; do not edit -->
# Java layouts

Where code lives in each base, under the project's base package. Bases
documented here: `layered`, `hexagonal`, `vertical-slice` and
`modular-monolith`.

The entry point, `Application`, sits in the base package itself in every
base.

## `layered`

| Package | Holds | May depend on |
|---|---|---|
| `controller` | HTTP endpoints | `service`, `dto`, `model`, `exception` |
| `service` | Business logic and transaction boundaries | `repository`, `client`, `model`, `dto`, `exception`, the event publishers of `messaging.outbox` |
| `repository` | Data access | `model` |
| `client` | Calls to other services over HTTP | `model`, `exception` |
| `model` | Entities and value types | nothing else in the project |
| `dto` | Request and response types | `model` |
| `config` | Framework configuration | anything |
| `exception` | Application exceptions | `model` |
| `messaging` | The event envelope, the outbox and its publishers, the listeners and the inbox | `model`; its listeners, `service` |
| `scheduling` | Scheduled jobs | `service` |

`controller` and `dto` are created by the `rest-api` add-on,
`messaging` by the messaging add-ons, `scheduling` by
`scheduled-jobs` and `client` by `generate-http-client`; the base
creates the rest.
Services call the event publishers in `messaging.outbox`, and the
listeners in `messaging.listener` call services.

Rules enforced by `ArchitectureTest`:

- A layer is only accessed from the layer above it: controllers call
  services, services call repositories. Controllers never use repositories
  directly.
- `model` does not depend on any other layer.
- Repositories do not use DTOs.

## `hexagonal`

Three rings. Dependencies point inwards only.

| Role | Holds | May depend on |
|---|---|---|
| Domain | Aggregates, value objects, domain events, domain exceptions | The JDK only |
| Inbound ports | One interface per use case | Domain |
| Outbound ports | What the application needs from outside | Domain |
| Use cases | Implementations of the inbound ports | Domain, ports |
| Inbound adapters | Translate the outside world into port calls | Inbound ports, domain |
| Outbound adapters | Implement outbound ports with a technology | Outbound ports, domain |
| Configuration | Bean definitions, transactions, framework setup | Anything |

Adapters get one sub-package per technology, for example
`adapter.in.rest`, `adapter.out.persistence` or, for the calls to other
services, `adapter.out.http`.

### Naming variants

The manifest's `naming` selects the package names. The rules are identical.

| Role | `ports-and-adapters` | `clean` | `onion` |
|---|---|---|---|
| Domain | `domain` | `entity` | `core.domain` |
| Inbound ports | `application.port.in` | `usecase.boundary.in` | `core.application.api` |
| Outbound ports | `application.port.out` | `usecase.boundary.out` | `core.application.spi` |
| Use cases | `application.usecase` | `usecase.interactor` | `core.application.service` |
| Inbound adapters | `infrastructure.adapter.in` | `adapter.in` | `infrastructure.in` |
| Outbound adapters | `infrastructure.adapter.out` | `adapter.out` | `infrastructure.out` |
| Configuration | `infrastructure.config` | `framework.config` | `infrastructure.config` |

### Framework-free core

The domain and the application ring (ports and use cases) import nothing
but the JDK and each other. Use cases are plain classes: no stereotype
annotations, no transaction annotations. They are registered as beans, and
given their transaction boundary, from the configuration package.

Rules enforced by `ArchitectureTest`:

- The domain depends only on itself and the JDK.
- The application ring depends only on itself, the domain and the JDK.
- Adapters call ports, never use case classes.
- Inbound and outbound adapters do not depend on each other.

## `vertical-slice`

Code is grouped by feature, not by layer.

| Package | Holds | May depend on |
|---|---|---|
| `features.<feature>` | Everything only that feature needs | `shared`, itself |
| `shared.<concept or concern>` | What several features need | Other `shared` packages |

A **feature** is one use case: one operation of the API, one reaction to
an event or one job. Its package name is the use case in lowercase
without separators (`countstock`), and its classes carry the use case as
a prefix:

| Class | Role |
|---|---|
| `<Feature>Endpoint` | Receives the HTTP request and maps it to the handler (with `rest-api`) |
| `<Feature>Listener` | Receives the event and passes it to the handler (with `messaging-consumer`) |
| `<Feature>Job` | Runs the handler on a schedule (with `scheduled-jobs`) |
| `<Feature>Handler` | The logic of the use case and its transaction boundary |
| `<System>Client` | Calls another service over HTTP; named after that service, not the feature |
| Records, entities, repositories | The feature's own input, output and data |

`shared` has one sub-package per concept (`shared.stock`: a model class,
its repository and its exceptions) or per concern (`shared.web`,
`shared.messaging`). Start in the feature; move a class to `shared` when
a second feature needs it. Model classes in `shared` enforce their own
invariants, so the rule is written once however many features use it.

Rules enforced by `ArchitectureTest`:

- Features do not depend on each other.
- `shared` does not depend on any feature.
- Every class is in a feature, in `shared` or in the base package itself.

## `modular-monolith`

One deployable split into modules. The reasoning is in horreo's ADR 0010.

| Package | Holds |
|---|---|
| `<module>` | The module's public API: interfaces other modules may call and event records they may listen to, written with JDK types |
| `<module>.…` | The module's internals, laid out as its base says |
| `shared` | Cross-cutting configuration and technical building blocks. No business logic. Depends on no module |

**A module is a small project of its own base.** The manifest gives each
`[[modules]]` entry a `base` (and a `naming` if it is `hexagonal`). Read
the section of that base in this file with `<base package>.<module>` in
place of the base package: a hexagonal `orders` module has
`orders.domain`, `orders.application.port.in` and so on. Every other
reference that says `<base package>` means the module package too, when
it is applied to a module.

The exception is what an add-on sets up once for the project, which the
`modular-monolith` section of its reference puts in the application's
`shared` module. Inside a vertical-slice module, the `shared.messaging`
and `shared.config` of an add-on reference are therefore
`<base package>.shared.messaging` and `<base package>.shared.config`,
not packages of the module; `<base package>.<module>.shared` holds only
what the features of that module share.

**Modules use each other only through the public API**, in one of two
ways:

| Way | Publishing or serving module | Using module |
|---|---|---|
| Call | An interface in the module package, implemented inside the module | Injects the interface |
| Event | A record in the module package, published with `ApplicationEventPublisher` | A method annotated with `@ApplicationModuleListener` |

A module listener runs after the publisher's transaction commits, in its
own transaction and on another thread; the publisher does not wait for
it. Prefer events when the publisher does not need an answer, and a call
when it does. Dependencies between modules must not form a cycle: if
`orders` calls `inventory`, `inventory` cannot listen to `orders`.

Where the two ends go inside a module:

| Module base | Serves the API or listens to events | Calls another module or publishes events |
|---|---|---|
| `hexagonal` | Inbound adapters: `<inbound adapters>.api`, `<inbound adapters>.events` | Outbound adapters: `<outbound adapters>.<other module>`, `<outbound adapters>.events` |
| `layered` | `service` implements the interface; listeners in `service` | `service` |
| `vertical-slice` | A feature: its handler implements the interface, or it has a `<Feature>Listener` | The handler of the feature |

In a hexagonal module the domain and the application ring never see
another module: the use case talks to an outbound port, and the adapter
behind it maps to the other module's API or to the module's public
event. A domain event and the public event it becomes are different
types, mapped in that adapter.

**The `shared` module** is declared open in its `package-info.java`, so
modules may use any of its sub-packages (`shared.config`, `shared.web`,
`shared.transaction`, `shared.messaging`). A bean that is not specific to
a module, such as a `Clock`, is declared there once.

**Names.** The application class sets
`FullyQualifiedAnnotationBeanNameGenerator`, so components of different
modules may have the same class name. Three kinds of name stay global and
must be unique across modules: `@Bean` method names, JPA entity names and
Spring Data repository names.

Rules:

- `ModularityTest`, in the base package, verifies with Spring Modulith
  that modules have no cycles and use only each other's public API.
- Each module has its own `ArchitectureTest`, in the module package of
  the test sources, with the rules of the module's base.

## Architecture tests

Every project has one `ArchitectureTest` in the base package of the test
sources; a `modular-monolith` has one per module, in the module package.
It uses ArchUnit and runs with the normal build. Rules use
`allowEmptyShould(true)` so they pass on a package that has no classes yet
and start applying as soon as code arrives.

When an add-on brings a rule, append it to this class as a new `@ArchTest`
field. In a `modular-monolith`, append it to the `ArchitectureTest` of
each module the add-on is applied to. Do not weaken or remove an existing rule to make code pass: fix the
code, or tell the user why the rule does not fit.
