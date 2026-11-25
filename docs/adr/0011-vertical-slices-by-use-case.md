# 0011. A vertical slice is one use case, and the HTTP contract is shared

Status: accepted

## Context

The `vertical-slice` base organises code by feature instead of by layer.
Three things had to be decided for it to be generated and verified:

- What a feature is. "Stock" and "count the stock of a SKU" are both
  reasonable answers, and they lead to very different packages.
- Where the contract-first HTTP types go. The `rest-api` add-on generates
  interfaces and records from one OpenAPI document, and a generated
  interface has to be implemented whole by one class.
- How features that react to the same events share a broker connection
  without depending on each other.

## Decision

**A feature is one use case**: one operation of the API, one reaction to
an event or one job. Its package, `features.<feature>`, holds everything
only that feature needs: the endpoint or listener, the handler with the
logic and the transaction, its own records and, when no other feature
uses them, its entities and repositories. Classes carry the feature name
as a prefix (`CountStockEndpoint`, `CountStockHandler`).

**`shared` holds what several features need**, in one sub-package per
concept (`shared.stock`) or concern (`shared.web`, `shared.messaging`).
Code moves there when a second feature needs it, not before.

**Two rules are enforced**: features never depend on each other, and
`shared` never depends on a feature.

**The HTTP contract stays one document and its generated types are
shared.** Each operation has its own tag, named after the feature, so the
generator produces one interface per feature (`CountStockApi`) in
`shared.api`. The endpoint of the feature implements it and maps the
generated records to the handler's input and output; handlers do not see
HTTP types.

**Each feature that consumes events is its own consumer.** It has its own
listener, its own consumer name in the inbox and, on the broker, its own
consumer group or queue. The envelope, the inbox and the retry
configuration are shared.

## Consequences

- Adding, changing or deleting a feature touches one package, plus the
  contract and a migration.
- The same event is read once per feature that reacts to it. The inbox
  key already includes the consumer, so each feature processes it once.
- Generated request and response records live outside the feature that
  uses them. Keeping one contract was preferred to one OpenAPI document
  per feature.
- Business rules that several features must enforce end up in a shared
  model class. When most of the code is shared that way, `hexagonal` is
  the better base, and the guide for choosing says so.

## Alternatives considered

- **A feature per resource or aggregate.** It becomes a small layered
  application per resource and loses the reason for slicing.
- **One tag per resource and one controller for all its operations.** The
  controller would belong to no feature, or features would depend on each
  other.
- **One listener per source dispatching to features.** It would sit in
  `shared` and depend on every feature it calls, breaking the second
  rule.
