# 0005. Wiring and transactions outside the application ring

Status: accepted

## Context

In the hexagonal base the domain and the application ring (ports and use
cases) must not depend on any framework. That is what makes them testable
with plain unit tests and in-memory fakes, and what lets
`ArchitectureTest` enforce the dependency rule mechanically.

Two framework concerns still have to reach the use cases:

- **Wiring.** Something has to create the use case objects and give them
  their outbound adapters.
- **Transactions.** A command must change its aggregate and, with the
  outbox, record its events in one transaction.

The usual Spring answer is `@Service` and `@Transactional` on the use case
class. Both are Spring annotations inside the application ring.

## Decision

Both concerns live in the configuration package of the infrastructure
ring.

- Use cases are plain classes with constructor injection and no
  annotations. A `@Configuration` class in the configuration package
  declares one `@Bean` per use case, typed as its inbound port.
- The transaction boundary is applied in the same place. The
  `persistence` add-on adds a small `UseCaseTransactions` helper that wraps
  a use case in a Spring AOP proxy with a `TransactionInterceptor`.
  Command ports get a read-write transaction and query ports a read-only
  one.
- Adapters depend on the inbound port interface, never on the use case
  class. `ArchitectureTest` already enforces this, so the proxy is always
  the object that is called.

Inbound adapters that need a wider boundary than one use case, such as a
message listener that records the event in the inbox and calls a use case
atomically, open their own transaction with a `TransactionTemplate`. The
use case proxy joins it.

## Consequences

- The application ring compiles against the JDK only. The rule
  "application depends only on itself, the domain and the JDK" holds
  without exceptions.
- Transaction boundaries are visible in one file per service instead of
  being spread over annotations.
- Every new use case needs one bean method. The `generate-use-case` skill
  writes it.
- The transaction semantics are a little coarser than per-method
  `@Transactional`: one attribute per port. A port that needs different
  attributes per method should be split, which is usually a design
  improvement anyway.

## Alternatives considered

- **`@Transactional` on use cases (the pragmatic option).** Many teams
  accept this single annotation in the application ring: it is
  declarative, familiar and keeps the configuration shorter. It is a
  reasonable choice. A project that prefers it should change the
  application rule in `ArchitectureTest` to also allow
  `org.springframework.transaction.annotation..`, and record that
  decision in its own ADR. horreo does not generate it by default because
  it couples the core to Spring and makes the rule less strict.
- **Transactions in inbound adapters only.** Each controller or listener
  would open a transaction around the port call. It keeps the core clean
  too, but duplicates the boundary in every adapter and makes it easy to
  forget one.
- **Component scanning of use cases** with a custom annotation owned by
  the project. It avoids bean methods, but the annotation still has to be
  understood by Spring, and the wiring becomes implicit.
