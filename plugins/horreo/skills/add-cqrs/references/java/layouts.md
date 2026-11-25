<!-- synced from shared/references/java/layouts.md; do not edit -->
# Java layouts

Where code lives in each base, under the project's base package. Bases
documented here: `layered` and `hexagonal`.

The entry point, `Application`, sits in the base package itself in every
base.

## `layered`

| Package | Holds | May depend on |
|---|---|---|
| `controller` | HTTP endpoints | `service`, `dto`, `model`, `exception` |
| `service` | Business logic and transaction boundaries | `repository`, `model`, `dto`, `exception` |
| `repository` | Data access | `model` |
| `model` | Entities and value types | nothing else in the project |
| `dto` | Request and response types | `model` |
| `config` | Framework configuration | anything |
| `exception` | Application exceptions | `model` |

`controller` and `dto` are created by the `rest-api` add-on; the base
creates the rest.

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
`adapter.in.rest` or `adapter.out.persistence`.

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

## Architecture tests

Every project has one `ArchitectureTest` in the base package of the test
sources. It uses ArchUnit and runs with the normal build. Rules use
`allowEmptyShould(true)` so they pass on a package that has no classes yet
and start applying as soon as code arrives.

When an add-on brings a rule, append it to this class as a new `@ArchTest`
field. Do not weaken or remove an existing rule to make code pass: fix the
code, or tell the user why the rule does not fit.
