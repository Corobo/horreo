# 0009. DDD and event-driven architecture are styles, not bases

Status: accepted

## Context

Domain-driven design and event-driven architecture are two of the most
common things a team asks for by name, so the catalog has to answer them.
The question is where they belong in the model of
[0001](0001-composable-bases-and-addons.md).

Neither is on the same axis as a base:

- A base answers "where does code live and what may depend on what".
  **DDD** answers "how is the domain modelled". Tactical DDD (aggregates,
  value objects, domain events, repositories) fits inside the domain of a
  hexagonal service; strategic DDD (bounded contexts) maps to services or
  to the modules of a modular monolith.
- **Event-driven** describes how services communicate. It is what results
  from combining publishing, consuming, an outbox, idempotent handlers and
  read models, on top of any base.

Listing them as bases would force a meaningless choice ("hexagonal or
DDD?"). Listing them as add-ons would create add-ons with no code of their
own.

## Decision

Treat both as **styles composed from a base and add-ons**, and make them
explicit in four places:

1. **Presets** (`catalog/presets.toml`): named starting points such as
   `ddd-service` and `event-driven-service` that `scaffold-project` offers
   first. A preset expands to a base and add-ons and leaves no trace in the
   manifest.
2. **A guide for choosing** in the scaffolding interview: when a layered
   CRUD service is enough, when a rich domain model pays for itself, when
   events are worth their operational cost.
3. **A tactical DDD reference** shared by the generators: invariants inside
   the aggregate, references between aggregates by identity, one aggregate
   per transaction, and the difference between a domain event and an
   integration event.
4. **An AsyncAPI contract** maintained by the messaging add-ons, mirroring
   the contract-first OpenAPI of `rest-api`. Versioned event contracts are
   what make consumers independent of the producer's code.

## Consequences

- The manifest stays minimal: a base and add-ons, nothing derived.
- Teams can ask for "a DDD service" or "an event-driven service" and get a
  sensible combination, while every piece remains optional and can be added
  later.
- Presets are checked by `horreo_manifest.py check-catalog`, so a preset
  can never name an incompatible combination.
- Nothing prevents an anaemic model on a hexagonal base. The generators
  steer towards rich aggregates, but modelling quality cannot be enforced
  by a layout.

## Alternatives considered

- **`ddd` as a base.** Matches how people talk, but duplicates `hexagonal`
  and misrepresents what DDD is.
- **`event-driven` as an add-on that pulls in the others.** One switch, but
  it hides which capabilities were added and removes the ability to choose
  only publishing or only consuming.
- **Recording the preset in the manifest.** It would say how the project
  started, not what it is now, and would be wrong after the first add-on.
