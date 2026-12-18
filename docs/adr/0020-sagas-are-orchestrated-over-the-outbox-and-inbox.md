# 0020. Sagas are orchestrated by a state machine over the outbox and inbox

Status: accepted (the `saga` add-on is experimental)

## Context

The `saga` add-on coordinates a business process that spans several
services, where each step commits in its own service and a failure
later on must undo the earlier steps with compensations. The brief asks
for a process manager with compensations, built on the messaging that
the other add-ons already provide:

- an outbox that stores outgoing messages in the same transaction as
  the change (`add-messaging-publisher`, ADR 0006);
- listeners that process each incoming message once through an inbox
  (`add-messaging-consumer`);
- one envelope for every message (ADR 0007).

The questions are where the process lives, how it is started, how
replies find it, and what makes it safe against duplicates and
concurrent replies.

## Decision

**Orchestration, in the service that owns the process.** One service
runs the saga and tells the others what to do; they answer with events.
Choreography (each service reacting to the others' events with no
coordinator) needs no add-on: it is `messaging-consumer` and
`messaging-publisher` on each side.

**The saga is a state machine in the domain**, named with a `Saga`
suffix (`OrderFulfilmentSaga`). It holds the current step and the data
the later steps and compensations need, and has one method per reply.
Each method checks that the reply fits the current step, moves to the
next one and records the **commands** to send, which the use case pulls
and hands to an outbound port, as with domain events. It imports
nothing but the domain and the JDK, so every path, compensations
included, is tested without a broker.

**It is started by the event that begins the process**, consumed from
the broker like any other, even when this service published it. The
use case that placed the order does not change, and the saga starts
only if that change was committed.

**Messages:**

- Commands go out through the existing outbox, in the same transaction
  as the saga's new state. Their type is named by the service that
  receives them (`io.github.corobo.shop.inventory.reserve-stock.v1`),
  which owns the command topic.
- Replies come in through one listener for the saga, with its own
  consumer group and inbox name, and are turned into calls to one
  inbound port per participant.
- A reply finds its saga by the saga's id (the order id) in its
  payload. Its `subject` stays the participant's own aggregate, as for
  any event (ADR 0007); the saga's commands have the saga's id as
  subject, since they are about it.

**Duplicates and concurrency, at two levels.** The inbox drops a message
delivered twice. A reply with the same meaning in a new message, or one
that arrives after the saga moved on, does not fit the current step and
changes nothing. The saga's row carries a version: an update that
expected an older one fails with `OptimisticLockingFailureException`,
the listener's retry reloads the saga, and the late reply is then
ignored.

**Compensations are commands too**, recorded when a later step fails,
for the steps already done (a declined payment releases the reserved
stock). The effect on this service's own aggregate (cancelling the
order) happens in the same transaction as the saga's last step.

**The saga's state is one row per instance** in its own table, written
with `JdbcClient`, like the outbox and the inbox.

**Not built, and said so in the skill:**

- **Timeouts.** A participant that never answers leaves the saga
  waiting. A deadline checked by a job (`scheduled-jobs`) is the
  intended way, not built.
- **Changes to the aggregate while the saga runs**, such as the
  customer cancelling the order between two steps, and a success
  outcome that changes the aggregate (confirming the order), which the
  skill asks for but has not built.
- **Failed compensations.** Participants are expected to make a
  compensation succeed eventually; the saga does not wait for its reply.
- **RabbitMQ**, and the `modular-monolith` base, where modules could run
  a saga over module events instead of the broker.

The add-on is **experimental**: it was built and tested once on a copy
of `java-hexagonal-orders` with a Kafka consumer added (a fulfilment
saga: reserve stock, charge the payment, release the stock and cancel
the order if the payment is declined), and applied cold by an agent
following the skill to build a different saga on another copy. Later
an agent built `examples/java-hexagonal-checkout` with it from the
skills alone, and CI builds that example. It stays experimental while
the gaps listed in the ROADMAP remain.

## Consequences

- A saga adds a domain class, its commands, one inbound port per
  participant, two outbound ports, a listener, an outbox adapter, a
  table and their tests. Existing use cases do not change.
- The service now consumes its own events. Its listener has its own
  consumer group, so it does not compete with other consumers of the
  topic.
- Command payloads are a contract owned by the receiving services; they
  must agree on them, as on any published event.

## Alternatives considered

- **A saga framework** (Axon, Eventuate Tram, Spring State Machine).
  More features, but its own programming model and runtime; the
  mechanism here is small enough to read and test in full.
- **Starting the saga from the use case** that changes the aggregate.
  Synchronous and one hop shorter, but every starting use case would
  change, and the saga would be coupled to it.
- **Choreography only.** No coordinator to write, but the process is
  spread over the services and its state is nowhere in particular,
  which is what this add-on exists to avoid.
