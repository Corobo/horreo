---
name: add-projections
description: Build read models (projections) in an existing horreo project from events published by other services. Use when the user wants a local read model, a materialized view or a denormalized copy of another service's data, a projection fed by Kafka or RabbitMQ events, CQRS read side from events, or queries that must not call another service. Keeps each projection idempotent and tolerant of out-of-order and duplicate events with an atomic upsert guarded by event time, and exposes it through query ports or services. Requires the cqrs, messaging-consumer and persistence add-ons and a horreo.toml manifest.
license: Apache-2.0
metadata:
  version: "0.1.0"
---

# Add projections

Keeps read models in this service's database, fed by events from other
services, so queries can be answered locally. Every projection applies
each event of a broker at most once (the consumer's inbox), is left as it
was by an event that arrives again, ignores events older than what it
already holds, and never moves back to an earlier state. Records
the `projections` add-on in `horreo.toml`.

`<skill>` stands for this skill's folder; `references/…` is relative to
it. Commands run from the project root.

## When to use / when not to use

Use it when this service needs to query data owned by another service
that publishes events about it. On a modular base a module's projection
can also be fed by the public events of another module of the
application; the reference says what was built.

Do not use it when:

- There is no `horreo.toml`. Offer `scaffold-project` or `adopt-project`.
- The data belongs to this service. Its own queries read its own tables
  (the query side of `cqrs`).
- A command of this service must decide with data that arrives in events
  of another service. That data is then a model of this service, not a
  read model, even when it only copies what the events say. Write the
  model with `generate-aggregate`, the operation that changes it with
  `generate-use-case` and the reaction with `generate-event-handler`.
  Those skills send read models here; this is not one, so do not come
  back for it. The model may lack what was announced before its reaction
  existed, for example an event that an existing listener ignored: tell
  the user, who decides how to load it.
- The add-on is applied and the user wants one more projection, the first
  one because it was applied with none, or one more source of events for
  a projection that exists. Follow the reference's sections 1 to 3 and
  the one of the base directly. The architecture rules are already there,
  and the manifest does not change. On a modular base, a module that has
  no projection yet still lacks its rules: see precondition 4.

## Preconditions

1. Read [references/conventions.md](references/conventions.md). It applies
   to everything this skill writes.
2. Check that Python 3.11 or newer is available (`python3 --version`). If
   it is not, do every manifest step by hand as described in
   [references/manifest.md](references/manifest.md), and say so in the
   summary.
3. Validate the manifest and stop on any problem:

   ```bash
   python3 <skill>/scripts/horreo_manifest.py validate
   ```

4. Stop if the add-on is already applied, and say so:

   ```bash
   python3 <skill>/scripts/horreo_manifest.py has-addon projections
   ```

   Exit code 0 means it is applied. One more projection, the first one
   of a project that has none, or one more source for a projection that
   exists, is not a second application: see *When not to use* above.

   On a modular base (`modular-monolith`) an applied add-on only means
   that its project-wide part is done. Ask which modules still lack the
   capability; if there are any, apply only the per-module part of the
   reference to them and skip the `add-addon` command in *Finish*. Stop
   only when no module is left.
5. Check the requirements with `has-addon`: `cqrs`, `messaging-consumer`
   and `persistence`. For each one missing, the reply says why it is
   needed (the query side, the events, the table) and asks to run the
   skill `add-cqrs`, `add-messaging-consumer` or `add-persistence`, not to
   apply the add-on. Stop until they are all applied.
6. Read `stack.language` and `architecture.base` with
   `horreo_manifest.py get`. If `references/<language>.md` does not exist,
   say the language is not supported by this skill yet and stop. If that
   reference has no section for the base, say the base is not supported
   yet and stop. Do not improvise.
7. Run the build as the language reference says. It must pass before
   anything changes.

## Inputs to ask the user

The catalog defines no options for `projections`. Ask:

| Input | Default | Notes |
|---|---|---|
| Projections | none | For each: its name (for example "order summary"), the events that feed it, and the fields each event contributes |
| Queries | one lookup by id per projection | What callers need to ask the projection |
| Modules | every module | Only when the base is modular: the modules that get this capability |

For each field, agree whether it is a **fact** (set once by one event,
such as the customer of an order) or **state** (changed by later events,
such as a status). Facts are filled in whenever their event arrives;
state follows the most recent event that brings it.

## Steps

Load `references/<language>.md` and follow, in order:

1. The section for the manifest's base: the projector, the store and
   the query, what each is called on that base and where it lives.
2. For each projection: the migration, the store with its guarded upsert,
   the query, and the dispatch of its events in the listener that the
   base section names (the existing one, or a new one of its own).
3. The tests and the architecture rules of the reference.

On a modular base (`modular-monolith`), the base section of the reference
says what is set up once for the project and what is repeated for each
chosen module; the module's own base decides where its code goes.

## Safety

- Create new files freely. Before changing an existing file (the
  listener, configuration, existing tests), show the diff and get
  confirmation.
- A projection is derived data: it never feeds the command side and is
  never the source of truth for this service's own decisions.
- Never edit an existing migration. Add a new one.
- Do not weaken an architecture rule to make the build pass.

## Verification

Run the full build as the language reference describes. The tests apply
events out of order and twice, through the store and through the broker,
and check the read model. If no container runtime is available, say so
and report the integration tests as not run.

With no projections yet (see the language reference), there is no store
and none of those tests: the build must pass with the architecture tests
green. Say that those tests come with the first projection.

The work is finished only when the build passes, including those tests
when there is a projection, and the architecture tests.

## Finish

Record the add-on:

```bash
python3 <skill>/scripts/horreo_manifest.py add-addon projections
```

Summarise in three to five lines: the projections, the events that feed
each one, how order and duplicates are handled, the queries available, the
fields that the contract does not say always come, if it has no list of
required fields, or that it requires and have no mark, and a suggested
next step (for example `add-rest-api` to expose the queries).
