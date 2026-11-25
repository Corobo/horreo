# 0012. Generators follow the manifest and never change it

Status: accepted

## Context

Bases and add-ons ([0001](0001-composable-bases-and-addons.md)) set a
project up. Most of the work that follows is repetitive in a different
way: one more aggregate, one more use case, one more endpoint, one more
event. The `generate-*` skills automate that, and three things had to be
decided for them to behave the same way on every base.

- An add-on is applied once and recorded in `horreo.toml`. A generator is
  used many times, and what it produces is ordinary project code.
- The words the generators are named after come from hexagonal
  architecture and tactical DDD ([0009](0009-ddd-and-event-driven-as-styles.md)).
  A `layered` or `vertical-slice` project has no ports and may have no
  aggregates in the strict sense, yet its users still need "a new
  operation" and "a new table with its class".
- What a generator can write depends on the add-ons present. An aggregate
  can be stored only if there is `persistence`; a domain event can leave
  the service only if there is `messaging-publisher`.

## Decision

**A generator reads the manifest and never writes it.** The base, the
naming, the modules and the add-ons decide where each piece goes. The
generated code is the only result; nothing about it is recorded.

**Idempotency is "the target already exists".** A generator looks for the
class, operation, event or migration it was asked for. If it is there, it
stops and says so, or offers to extend it when that is what the user
meant. It never regenerates a file over the user's edits.

**Every generator means something on every base.** The reference of each
generator has one section per base that maps the generator's pieces to
that base:

| Generator | `hexagonal` | `layered` | `vertical-slice` |
|---|---|---|---|
| `generate-aggregate` | Aggregate, value objects and repository port in the framework-free rings; mapping in the persistence adapter | Model class that keeps its own invariants, and its repository | Model class and repository in the feature that needs them, or in `shared.<concept>` |
| `generate-use-case` | Inbound port, input record, use case class, bean with its transaction | A method of a service | A feature: a handler and its records |
| `generate-endpoint` | Operation in the contract and a method of an inbound REST adapter | Operation and a controller method | Operation tagged with the feature and its `<Feature>Endpoint` |
| `generate-domain-event` | Domain event recorded by the aggregate, mapped to an integration event in the outbound messaging adapter | Event published by the service through the outbox | Event published by the handler through the outbox |
| `generate-event-handler` | Inbound messaging adapter that calls an inbound port | Listener that calls a service | A feature with a `<Feature>Listener` |

In a `modular-monolith` a generator asks which module the code belongs to
and applies the section of that module's base inside the module package
([0010](0010-modules-are-small-projects.md)).

**Missing optional add-ons shrink the output; missing required ones stop
the generator.** `generate-aggregate` without `persistence` writes the
model and the repository port, and says that nothing stores it yet. `generate-endpoint` without `rest-api` stops and offers
`add-rest-api`: there is no contract to add the operation to.

**Generators compose instead of overlapping.** Each one does one thing and
names the next: an aggregate, then the use case that works on it, then
the endpoint that exposes it. A generator creates a piece owned by
another only when it cannot compile without it, and then in its smallest
form (an outbound port with the one method the use case calls).

**Tests are part of the output.** Each generator writes the tests of the
layer it writes, of the kind the conventions give that layer.
`generate-tests` covers code that already exists.

**The tactical rules are shared.** A reference common to the generators
states how the domain is modelled: invariants inside the aggregate,
references between aggregates by identity, one aggregate per transaction,
domain events against integration events, and how an aggregate is rebuilt
from stored state.

## Consequences

- The manifest stays a description of the project's structure, small
  enough to read. How many aggregates or endpoints exist is found in the
  code.
- A generator can be used on a project adopted with a manifest written by
  hand, because it trusts the layout the manifest declares, not a record
  of earlier runs.
- The same request produces different shapes on different bases. That is
  intended, and each reference states the mapping at its top so the user
  is told what they will get.
- The matrix of generators, bases and add-on variants is large. Sections
  that were not built are marked as such in the reference rather than
  left implied.

## Alternatives considered

- **Recording generated pieces in the manifest.** It would allow listing
  aggregates or endpoints without reading code, but the record goes stale
  with the first manual rename and then misleads every later skill.
- **Generators only for `hexagonal`.** The names fit that base best, but
  the other bases would be left with scaffolding and no way to grow.
- **One `generate-feature` skill that writes the whole slice from the
  table to the endpoint.** Fast for CRUD, and it steers towards the
  anaemic model the conventions argue against: the endpoint shapes the
  aggregate instead of the rules shaping it.
