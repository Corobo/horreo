---
name: add-event-sourcing
description: Experimental. Event source aggregates of an existing hexagonal horreo project. Use when the user wants event sourcing, an event store, aggregates rebuilt (rehydrated) from their events, an append-only history or audit trail of every change, or optimistic concurrency on aggregate versions. Stores each aggregate as a stream of events in a PostgreSQL table behind the existing repository port, so use cases do not change, keeps a current-state view for queries in the same transaction, and pins the stored JSON of every event with a contract test. No snapshots or upcasting yet. Requires the cqrs and persistence add-ons and a horreo.toml manifest.
license: Apache-2.0
metadata:
  version: "0.1.0"
---

# Add event sourcing

**Experimental.** Converts aggregates so that they are stored as the
sequence of events that changed them: an append-only event store in the
project's database, aggregates rebuilt by replaying their events, and an
optimistic lock on each aggregate's version. The repository port and the
use cases stay as they are; the current-state table becomes a view kept
in the same transaction. Records the `event-sourcing` add-on in
`horreo.toml`. The design is in horreo's ADR 0019.

`<skill>` stands for this skill's folder; `references/…` is relative to
it. Commands run from the project root.

## When to use / when not to use

Use it when the history of an aggregate is worth keeping as data: audit,
temporal questions ("what did this order look like on Monday"), or
events that must never be lost between the change and its record.

Do not use it when:

- There is no `horreo.toml`. Offer `scaffold-project` or `adopt-project`.
- The user only wants other services to hear about changes. That is
  `add-messaging-publisher` with domain events; the state can stay
  stored as it is.
- The user wants a read model of *another* service's events. That is
  `add-projections`.
- The aggregate's table holds data that must be kept. This skill does
  not import existing rows into the event store; say so and stop for
  that aggregate.

Tell the user up front that this add-on is **experimental**: one
example of the repository uses it and is built continuously, but known
gaps remain (listed in the reference), and it has no snapshots or upcasting of old events yet.

## Preconditions

1. Read [references/conventions.md](references/conventions.md) and
   [references/domain.md](references/domain.md). They apply to everything
   this skill writes.
2. Check that Python 3.11 or newer is available (`python3 --version`). If
   it is not, do every manifest step by hand as described in
   [references/manifest.md](references/manifest.md), and say so in the
   summary.
3. Validate the manifest and stop on any problem:

   ```bash
   python3 <skill>/scripts/horreo_manifest.py validate
   ```

4. Check whether the add-on is already applied:

   ```bash
   python3 <skill>/scripts/horreo_manifest.py has-addon event-sourcing
   ```

   Exit code 0 means the event store exists. Ask which aggregates are
   still stored as state; if the user wants to convert one, follow only
   the per-aggregate part of the reference and skip the `add-addon`
   command in *Finish*. Otherwise stop and say it is applied.
5. Check the requirements with `has-addon`: `cqrs` (the query side reads
   views, never the aggregate) and `persistence` (the store is a table).
   For each one missing, the reply says why it is needed and asks to
   run the skill `add-cqrs` or `add-persistence`, not to apply the add-on.
   Stop until both are applied.
6. Read `stack.language` and `architecture.base` with
   `horreo_manifest.py get`. If `references/<language>.md` does not exist,
   say the language is not supported by this skill yet and stop. If that
   reference has no section for the base, say the base is not supported
   yet and stop. Do not improvise.
7. Run the build as the language reference says. It must pass before
   anything changes.

## Inputs to ask the user

The catalog defines no options for `event-sourcing`. Open the round by
saying that the add-on is experimental (see above), then ask:

| Input | Default | Notes |
|---|---|---|
| Aggregates | none | Which aggregates to convert. List those that have a repository and a persistence adapter |
| Existing data | none | Confirm, per aggregate, that its table holds nothing that must be kept. Stop for any that does |
| Events | the events the aggregate already records | Every change of state must be an event. For each operation that changes state without recording one, agree the event's name (past tense, in the business language) and what it carries |

If the project has no aggregate with a persistence adapter yet, only
the event store is added; say so, and that running this skill again
converts an aggregate once `generate-aggregate` has created it.

Before writing, show for each aggregate the list of its events and, for
each, the fields it carries and the state it sets. Every field of the
aggregate must be set by some event, and the creation event must come
first. This is the cheapest moment to correct a misunderstanding.

## Steps

Load `references/<language>.md` and follow, in order:

1. Once per project: the event store table and the event store classes.
2. For each chosen aggregate, in the section for the manifest's base:
   the aggregate rewritten as the fold of its events, the codec that
   gives each event its stored form, the projector that keeps the
   current-state view, and the repository adapter that replaces the
   state-stored one.
3. The mapping of a version conflict to an HTTP response, when the
   `rest-api` add-on is applied.
4. The tests and the architecture rule of the reference.

## Safety

- This skill changes existing code: the aggregate, its persistence
  adapter, the error handler and their tests. Show the diff of each and
  get confirmation before changing it. New files can be created freely.
- Use cases, ports, controllers and query services must not change. If
  following the reference seems to need it, stop and ask.
- Never edit an existing migration, and never drop or empty the old
  table: it becomes the view.
- Do not add events the user did not agree, and do not weaken an
  architecture rule to make the build pass.

## Verification

Run the full build as the language reference describes. The tests
rebuild aggregates from their stored events, append only new events,
refuse an append to a stream that changed since it was loaded, and read
each event's pinned stored form. If no container runtime is available,
say so and report the integration tests as not run.

The work is finished only when the build passes, including those tests
and the architecture tests.

## Finish

Record the add-on (only the first time; see *Preconditions*):

```bash
python3 <skill>/scripts/horreo_manifest.py add-addon event-sourcing
```

Summarise in three to five lines: the aggregates converted and their
events, where the event store and the views live, how a concurrent
change is reported, that the stored form of each event is now a
contract pinned by a test, and that the add-on is experimental (no
snapshots or upcasting).
