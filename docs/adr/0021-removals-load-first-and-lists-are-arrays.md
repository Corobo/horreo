# 0021. A removal loads what it removes, and a list is an array

Status: accepted

## Context

The generators ([0012](0012-generators-follow-the-manifest.md)) wrote
creations and changes. Reads and removals were missing from
`generate-use-case` and `generate-endpoint`, and two things about them
had to be the same on every base before any listing was written.

- **What a `DELETE` answers when the resource does not exist.** HTTP
  allows both `404` and `204`. The method is idempotent either way: RFC
  9110 asks that repeating the request leaves the server in the same
  state, not that it gets the same answer.
- **What a read looks like without the `cqrs` add-on, and what a list
  answers.** With `cqrs` a read is a query port that returns views
  ([add-on reference](../../plugins/horreo/skills/add-cqrs/references/java.md)).
  Without it each base already had a place for a read, and nothing said
  what a list of them is over HTTP.

## Decision

**A removal is a command with the shape of every other command: load,
ask the model, act.** The use case loads the aggregate, calls the
aggregate's rule when one can refuse the removal, and deletes it through
the repository. Loading something that does not exist raises
`<Aggregate>NotFoundException`, as it does in every other command.

**Over HTTP that is `204`, `404` or `409`.** `DELETE` answers `204`
without a body when the resource existed and is gone, `404` when it does
not exist (which includes a repeated request) and `409` when a rule of
the model refuses. The endpoint never catches the not-found exception
to answer `204`.

**A removal deletes the row and records no domain event.** Keeping the
thing and marking it (cancelled, archived) is a change of state, an
ordinary command the user names with its own verb. An event that tells
others the thing is gone is not built.

**A read is whatever the base already calls a read.** With `cqrs` on
`hexagonal`, a query port over a read port that returns views; on
`layered`, a read-only method of the service that returns the model
object; on `vertical-slice`, a feature whose read-only handler returns
its own record. A read of one thing that is missing is the same
not-found exception: raised by the service or the handler, or by the
inbound adapter when a query port returns an empty `Optional`.

**A list is a JSON array in an order the use case states.** It answers
`200` and `[]` when nothing matches, never `404`. What narrows it is a
query parameter. It is not paged, unless the user asks for it
([0031](0031-a-page-is-an-array-too.md)).

## Consequences

- One error mapping serves reads, changes and removals: the not-found
  exception is mapped once per aggregate and the endpoint adds nothing
  for `DELETE`.
- A client that retries a `DELETE` whose first answer was lost gets
  `404` and has to treat it as success. The skill says so when it shows
  the operation, because some clients expect `204` both times.
- The aggregate can refuse its own removal in the same way it refuses
  any other operation, and that rule is unit tested with the model.
- A removal costs one read before the delete.
- An unpaged array is only right for sets that stay small. Changing a
  published operation from an array to a page object breaks its
  clients, so a list that may grow should be given its required filter
  from the start, or be paged from the start.

## Alternatives considered

- **`204` whether or not the resource existed.** Simpler for retrying
  clients, and common. It needs a second shape of command (delete
  without loading, or catch and ignore), hides a wrong id from the
  caller, and leaves a rule that can refuse with nothing to check. It
  can be added later as an option without changing what was built.
- **Soft delete by default** (a `deleted_at` column). It changes every
  query of the aggregate and its unique constraints; that is a modelling
  decision for the user, expressed as a state change.
- **A page object (`items`, `total`) for every list.** Safer for sets
  that grow, but it brings parameters, limits and ordering rules that
  none of the bases has conventions for yet.
