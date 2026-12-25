<!-- synced from shared/references/domain.md; do not edit -->
# Domain modelling

How the `generate-*` skills model a domain. These are the tactical
patterns of domain-driven design, kept to what changes the code that gets
written. They apply on every base; the language reference of each skill
says where the pieces go.

## Vocabulary

| Term | Meaning |
|---|---|
| Aggregate | A cluster of objects changed together and kept consistent as one unit. Its **root** is the only object the rest of the code holds and calls |
| Entity | An object with an identity that lasts while its attributes change |
| Value object | An object defined by its attributes: immutable, compared by value, valid from construction |
| Repository | Stores and loads whole aggregates, one repository per aggregate root |
| Domain event | A fact that happened inside the service, in domain types and in the past tense |
| Integration event | The versioned contract other services receive |

## Rules

### 1. The aggregate enforces its own rules

Every rule that must hold for the aggregate to be valid lives in the
aggregate, and no caller can skip it.

- State changes through methods named after what happens in the business
  (`cancel`, `reserve`, `changePrice`), not through setters.
- A method checks its rule first and changes state only if it holds. A
  broken rule raises a domain exception that names the rule.
- Creation is a rule too: a factory method or a constructor that refuses
  an invalid aggregate. There is no way to build an invalid one and fix
  it later.
- Collections are handed out as unmodifiable copies.

A service or handler that reads fields, decides, and writes fields back
is the sign that a rule escaped. Move the decision into a method of the
aggregate.

One kind of rule cannot live there: a rule about the whole set, such as
"no two coupons share a code". One aggregate cannot see the others, so
the use case that creates or renames asks the repository, and a unique
constraint in the database closes the gap between two simultaneous
requests.

### 2. Value objects carry the small rules

Wrap a value in its own type when it has a rule of its own (a quantity
above zero, a percentage within a range), when it is an identity
(`OrderId`), or when two values of the same primitive type could be
swapped by mistake. The type
validates in its constructor, so the rule is written once.

Do not wrap every primitive. A value with no rule and no risk of
confusion stays a primitive, and so does one whose only rule is that it
must be present: the aggregate checks that where the value comes in.

### 3. Aggregates refer to each other by identity

An aggregate holds the id of another aggregate, never the object. An
`Order` has a `CustomerId`, not a `Customer`.

This keeps each aggregate loadable and storable on its own, and it is
what makes the next rule possible.

### 4. One transaction changes one aggregate

A use case loads one aggregate, calls it and saves it. When a change in
one aggregate must lead to a change in another, the first records a
domain event and the second reacts to it in its own transaction.

Reading several aggregates to decide is fine. Creating several instances
of the same aggregate type in a batch job is fine. Changing two
different aggregates in one transaction is the case to stop at: ask the
user whether they really are two aggregates, or one.

### 5. Keep aggregates small

Start with the root and the parts that cannot be valid without it (an
order and its lines). Anything that has its own lifecycle, or that is
changed by different people at different times, is another aggregate
referred to by id.

### 6. Domain events and integration events are different types

A **domain event** is recorded by the aggregate when something happens:
`OrderPlaced`, with domain types, no version and no transport concerns.
The aggregate collects its events; the use case hands them over after
saving, in the same transaction.

An **integration event** is what leaves the service: a versioned payload
(`OrderPlacedV1`) with JDK types only, wrapped in the envelope. It is a
published contract, so it changes only in compatible ways; an
incompatible change is a new version.

The mapping from one to the other is explicit and lives at the edge,
next to the code that publishes. Not every domain event becomes an
integration event, and the domain model can be refactored without
changing what other services receive.

In the `layered` and `vertical-slice` bases there is no separate domain
event type: the service or handler that performs the operation tells a
publisher component what happened, and that component maps the model
object straight to the integration event, in the same transaction.

### 7. Rebuilding from stored state is not creation

Loading an aggregate must not run the creation rules again or record a
creation event. The aggregate offers a second way in, by convention a
factory named `restore`, that takes the stored state as it is. Only the
repository implementation calls it.

When the model class is also the persistence mapping (the `layered` and
`vertical-slice` bases), the persistence framework's own no-argument
constructor plays that part and no `restore` is needed.

### 8. Repositories speak in aggregates

A repository saves and loads the whole aggregate by the root's id, plus
the few finders the use cases need, named in domain terms
(`findPendingPlacedUpTo`). It returns aggregates, never rows or partial
objects; the one exception is the ids of the aggregates that a job
handles one by one. Queries that only feed a screen are not repository
methods: with `cqrs` they are read ports that return views.

## What to ask the user

A generator cannot invent a domain. Before writing an aggregate it needs,
in the user's words:

- what the thing is called and what identifies it,
- what it holds,
- **the rules**: what must always be true, and what is not allowed,
- what happens to it (the operations), and which of those others need to
  know about (the events).

If the user gives only fields, ask for the rules once. If there are
none, say that the result will be a data holder and generate it anyway:
a simple model is a valid answer for simple data.
