# 0030. New aggregates refuse simultaneous changes unless the user asks otherwise

Status: accepted. Changes the default of
[ADR 0029](0029-simultaneous-changes-are-detected-by-choice.md); the rest
of that record stands.

## Context

ADR 0029 gave aggregates a version column that refuses the second of two
simultaneous changes, and left it as a question whose default was no, so
that a request that said nothing got what it got before.

That default keeps the silent failure for whoever does not know the
question. A lost change leaves no error, no log line and no failing test:
it is found late, in the data. The conflict of a version is an exception
with a name, answered with a `409`.

## Decision

**`generate-aggregate` adds the version to every aggregate it stores**,
says so in the model it shows for confirmation, and leaves it out only
when the user asks.

**Also when the aggregate has no operation yet.** Its first operation is
usually written minutes later by `generate-use-case`, which does not
touch the mapping: if the version waited for an operation, nothing would
add it. The test that commits a change over a stale one is written only
when there is an operation to commit.

**Nothing else changes by itself.** Aggregates already generated stay as
they are. `add-persistence`, which maps aggregates that exist, does not
add the version; it tells the user, and `generate-migration` adds it.

## Consequences

- The callers of a new aggregate have a conflict to handle: a `409` that
  `generate-endpoint` writes, a retry in a consumer, the next run in a
  job. A listener of another module's event has no retry, as ADR 0029
  says.
- Where the model class is the entity (`layered`, `vertical-slice`),
  `save` of a new object whose id exists fails instead of overwriting the
  stored one.
- An aggregate that never changes has a column it does not use.
- An aggregate generated without operations has no test of a stale
  change, and no other skill adds it with the first operation.

## Alternatives considered

- **Keep asking, with no as the default**: the person who most needs the
  question is the one who accepts the defaults.
- **Only when the aggregate has an operation that changes it**: an
  aggregate generated bare would stay unprotected for good.
- **Add it in `generate-use-case`, with the first operation**: a second
  migration and a change of mapping in the middle of another task.
- **Add it in `add-persistence` too**: those models exist, may have
  callers that rely on `save` overwriting, and the question belongs to
  their owner.
