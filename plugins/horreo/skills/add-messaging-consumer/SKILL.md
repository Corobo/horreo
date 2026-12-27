---
name: add-messaging-consumer
description: Consume integration events from Kafka or RabbitMQ in an existing horreo project, idempotently. Use when the user wants a Kafka consumer or listener, a RabbitMQ queue listener, to react to events from another service, an event handler, an inbox or idempotent consumer, retries with back-off, or a dead-letter queue (DLQ) or dead-letter topic (DLT). Reads the CloudEvents envelope, records each event id in an inbox table in the same transaction as the work so duplicates are skipped, retries failures and dead-letters what cannot be processed, and documents the subscription in AsyncAPI. Requires the persistence add-on and a horreo.toml manifest.
license: Apache-2.0
metadata:
  version: "0.1.0"
---

# Add a messaging consumer

Makes the service react to events published by other services, over
Kafka or RabbitMQ. Each message is unwrapped from the shared CloudEvents
envelope, checked against an inbox so that a redelivered event is
applied only once, and handed to a use case or service. Failures are
retried with back-off; what still fails goes to a dead-letter topic or
queue. While the database cannot be reached, or its disk is full, the
events wait instead. Records the `messaging-consumer` add-on in
`horreo.toml`.

`<skill>` stands for this skill's folder; `references/…` is relative to
it. Commands run from the project root.

## When to use / when not to use

Use it the first time a horreo project consumes events from a broker.

Do not use it when:

- There is no `horreo.toml`. Offer `scaffold-project` or `adopt-project`.
- The add-on is applied and the user wants to handle one more event. Use
  `generate-event-handler`.
- The goal is a read model of another service's data. Apply this skill
  first, then `add-projections`.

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
   python3 <skill>/scripts/horreo_manifest.py has-addon messaging-consumer
   ```

   Exit code 0 means it is applied. Name `generate-event-handler` as the skill
   that handles one more event.

   On a modular base (`modular-monolith`) an applied add-on only means
   that its project-wide part is done. Ask which modules still lack the
   capability; if there are any, apply only the per-module part of the
   reference to them and skip the `add-addon` command in *Finish*. Stop
   only when no module is left.
5. The inbox needs a database. If `has-addon persistence` fails, say that
   `persistence` is required because the inbox is a table of the
   project's database, offer to apply `add-persistence` first, naming
   that skill, and stop until it is applied.
6. Read `stack.language` and `architecture.base` with
   `horreo_manifest.py get`. If `references/<language>.md` does not exist,
   say the language is not supported by this skill yet and stop. If that
   reference has no section for the base, say the base is not supported
   yet and stop. Do not improvise.
7. Run the build as the language reference says. It must pass before
   anything changes.

## Inputs to ask the user

Ask in one round.

| Input | Default | Notes |
|---|---|---|
| Broker | the publisher's, if `messaging-publisher` is applied; otherwise ask | `kafka` or `rabbitmq` |
| Idempotency | `inbox` | The only value in the catalog today |
| Source | none | The topic (Kafka) or exchange (RabbitMQ) the events come from, as the producer documents it |
| Events to handle | none | For each: its type (for example `io.github.corobo.shop.orders.order-placed.v1`), the payload fields needed, and what it triggers (an existing or new use case or service) |
| Retries | 2 retries after the first delivery (3 attempts), back-off from 1 s doubling | Configured as the number of retries; then the message is dead-lettered. A database that cannot be reached, or whose disk is full, has no limit of retries. With RabbitMQ at least 1: with 0 a message goes round without a pause while the disk is full |
| Modules | every module | Only when the base is modular: the modules that get this capability |

The source, the types and the fields come from the producer's
contract, never from a guess: the type string carries the producer's
base package. Take them from the producer's AsyncAPI document when the
user gives its path (in a repository with several services, usually
`<producer folder>/src/main/resources/asyncapi.yaml`): the source is the
channel's `address`, each type is a message's `name` under
`components.messages`, and the fields are the schema of its `data`.
The user may state the contract instead, or give a sample message. If
there are events to handle and none of these is given, ask for the
path to the producer's AsyncAPI document and stop until you have it.
Only the fields the consumer needs are mapped; unknown fields are
ignored, so the producer can add fields freely.

## Steps

Load `references/<language>.md` and follow, in order:

1. Its common steps: dependencies, the inbox table, the envelope and the
   configuration of retries and dead letters.
2. The part for the chosen broker: the listener, the subscription and the
   dead-letter destination.
3. The section for the manifest's base: where the listener, the inbox and
   the payload records live, and what they call.
4. For each event: the payload record, the mapping to the use case's
   input, and its entry in the AsyncAPI document.
5. The tests and the architecture rules of the reference.

On a modular base (`modular-monolith`), the base section of the reference
says what is set up once for the project and what is repeated for each
chosen module; the module's own base decides where its code goes.

## Safety

- Create new files freely. Before changing an existing file (the build
  file, configuration, existing classes or tests), show the diff and get
  confirmation.
- A listener holds no business logic: it unwraps, deduplicates and calls
  one use case or service per event.
- Never acknowledge a message whose work failed; let it be retried and
  then dead-lettered.
- Do not weaken an architecture rule to make the build pass.

## Verification

Run the full build as the language reference describes. The integration
test needs a container runtime: it publishes an event to the broker,
another message with the same event id and other data, and an unreadable
message, and checks the effect, the deduplication, the dead letter and
that an event outlasts a database that cannot be reached. If no container
runtime is available, say so and report the test as not run.

With nothing to consume yet (see the language reference), there is no
listener and no integration test: the build must pass with the inbox
migration applied, the application context starting and the architecture
tests green. Say that the integration test comes with the first
listener, through `generate-event-handler`.

The work is finished only when the build passes, including that test
when there is a listener, and the architecture tests.

## Finish

Record the add-on:

```bash
python3 <skill>/scripts/horreo_manifest.py add-addon messaging-consumer --set broker=<broker> --set idempotency=inbox
```

Summarise in three to five lines: the events handled and what each one
triggers, where they are read from and where failures end up, how
duplicates are detected, the fields that the contract does not say always
come, if it has no list of required fields, and a suggested next step (for
example `add-projections` to keep a read model from these events).
