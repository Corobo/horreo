# 0020. Sagas are orchestrated by a state machine over the outbox and inbox

Status: accepted (the `saga` add-on is experimental). Extended with
deadlines, the cancellation of the aggregate and the outcome on success:
see *Cancellations, deadlines and late answers*.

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

- **A last step that cannot be undone** in an aggregate that may be
  cancelled while it runs. The aggregate would have to refuse.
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
skills alone, and CI builds that example, without what the next section
adds. It stays experimental while the gaps listed in the ROADMAP remain.

## Cancellations, deadlines and late answers

The first version left three things out: a participant that never
answers, somebody else cancelling the aggregate between two steps, and a
success that changes the aggregate. They share one problem. The saga
stops waiting while a participant is still working, and its success
arrives later; ignoring it, as any reply that does not fit, would leave
the stock reserved for good.

**A cancelled saga remembers the step that had not been answered**, in a
column that is emptied when the answer arrives. A late success sends its
compensation, once; a late failure sends nothing. So every step needs a
compensation, the last one included.

**The saga learns of the cancellation from the aggregate's own event**,
through the listener it already has. The use case that cancels does not
change. The saga undoes the steps done, the last one first, and ends
`CANCELLED`, also when it had already completed. Its own cancellations
come back as the same event and find it ended. It reads only the id of
the aggregate from that event: undoing must not depend on a reason that
a release does not know.

**The outcome is applied in the transaction of the saga's last step**, on
success as on failure, by one class that every use case after the start
goes through. That class looks at the aggregate first: if it is already
cancelled and the event is still on its way, the saga is cancelled
before the reply is applied, so nothing new is asked of anybody.

**A cancellation and the last reply only meet in the aggregate's row.**
With a version there (ADR 0029, and by default since ADR 0030) one of the two fails: the reply is
retried and compensates, or the caller of the cancellation gets the
conflict. Without it both commit and one overwrites the other. The event
of the cancellation then undoes everything and cancels the aggregate
again if it was left confirmed, so this service and the participants end
right. The aggregate's events may not: when the cancellation is the one
that overwrites, `order-confirmed` can be the last thing other services
hear of a cancelled order. The skill says so and recommends the version;
it does not require it, since the aggregate may be older than the saga.

**Each step has a deadline, stored with the saga.** A job of
`scheduled-jobs` finds the sagas past it, through a partial index, and
gives up on each in its own transaction. A reply, or the job of another
instance, that comes at the same moment is settled by the version of the
saga's row. Without that add-on the saga has no deadlines and the skill
says what that means.

## Consequences

- A saga adds a domain class, its commands, one inbound port per
  participant and one for the cancellation, two outbound ports, a
  listener, an outbox adapter, a table, a job and their tests. Existing
  use cases do not change; the aggregate gains the operation of the
  success, if it has none.
- Participants must accept a compensation that arrives long after they
  answered.
- Sagas generated before keep working as they are; nothing is added to
  them.
- The service now consumes its own events. Its listener has its own
  consumer group, so it does not compete with other consumers of the
  topic.
- Command payloads are a contract owned by the receiving services; they
  must agree on them, as on any published event.

## Alternatives considered

- **Compensating the unanswered step at once**, without waiting for its
  answer. It needs no memory, but the participant may read the
  compensation before it has done the work, find nothing to undo and do
  the work afterwards.
- **Asking again after a deadline** instead of giving up. The outbox and
  the broker already deliver the command; a second one helps only a
  participant that lost it.
- **Locking the aggregate's row in the reply.** It does not stop a
  cancellation that read the row before.
- **A saga framework** (Axon, Eventuate Tram, Spring State Machine).
  More features, but its own programming model and runtime; the
  mechanism here is small enough to read and test in full.
- **Starting the saga from the use case** that changes the aggregate.
  Synchronous and one hop shorter, but every starting use case would
  change, and the saga would be coupled to it.
- **Choreography only.** No coordinator to write, but the process is
  spread over the services and its state is nowhere in particular,
  which is what this add-on exists to avoid.
