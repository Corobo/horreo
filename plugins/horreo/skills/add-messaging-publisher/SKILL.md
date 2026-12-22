---
name: add-messaging-publisher
description: Publish integration events from an existing horreo project to Kafka or RabbitMQ with a transactional outbox. Use when the user wants to publish domain events, send events or messages to Kafka topics or RabbitMQ exchanges, build an event-driven service, implement the outbox pattern with a relay, or guarantee at-least-once delivery without losing events. Writes events to an outbox table in the same transaction as the change, relays them with a ShedLock-guarded scheduler in a CloudEvents envelope, and documents them in AsyncAPI. Requires the persistence add-on and a horreo.toml manifest.
license: Apache-2.0
metadata:
  version: "0.1.0"
---

# Add a messaging publisher

Publishes the service's integration events to a broker without losing
any: each event is written to an outbox table in the same transaction as
the state change, and a relay sends it to Kafka or RabbitMQ afterwards.
Every event travels in the same CloudEvents-compatible envelope and is
described in the service's AsyncAPI document. Records the
`messaging-publisher` add-on in `horreo.toml`.

`<skill>` stands for this skill's folder; `references/…` is relative to
it. Commands run from the project root.

## When to use / when not to use

Use it when other services must learn about changes in this one.

Do not use it when:

- There is no `horreo.toml`. Offer `scaffold-project` or `adopt-project`.
- The add-on is applied and the user wants to publish one more event. Use
  `generate-domain-event`.
- The events never leave the service. In-process listeners need no broker.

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
   python3 <skill>/scripts/horreo_manifest.py has-addon messaging-publisher
   ```

   Exit code 0 means it is applied. Name `generate-domain-event` as the skill
   that publishes one more event.

   On a modular base (`modular-monolith`) an applied add-on only means
   that its project-wide part is done. Ask which modules still lack the
   capability; if there are any, apply only the per-module part of the
   reference to them and skip the `add-addon` command in *Finish*. Stop
   only when no module is left.
5. The outbox needs a database. If `has-addon persistence` fails, say that
   `persistence` is required because the outbox is a table written in the
   same transaction as the change, offer to apply `add-persistence` first,
   naming that skill, and stop until it is applied.
6. Read `stack.language` and `architecture.base` with
   `horreo_manifest.py get`. If `references/<language>.md` does not exist,
   say the language is not supported by this skill yet and stop. If that
   reference has no section for the base, say the base is not supported
   yet and stop. Do not improvise.
7. Run the build as the language reference says. It must pass before
   anything changes.

## Inputs to ask the user

Ask in one round. Use [references/choosing.md](references/choosing.md) if
the user is unsure about the broker.

| Input | Default | Notes |
|---|---|---|
| Broker | none: always ask | `kafka` or `rabbitmq` |
| Outbox | `true` | Only `true` is implemented. If the user wants to publish without an outbox, explain that events can then be lost between the commit and the send, and stop if they insist |
| Format of the event types | `{base-package}.{event-name}.v{major}` | Name the default with an example of the project; the user may have a convention of their own. *Another format for the event type* in `references/java/messaging.md` says what it may contain. When the add-on is already applied (one more module), do not ask: follow the recorded one |
| Events to publish | the domain events that exist, if any | For each: its integration event name and payload fields |
| Modules | every module | Only when the base is modular: the modules that get this capability |

Events are a public contract. Propose payloads with what consumers need
(ids, the facts of the change) and nothing internal, and confirm them.

## Steps

Load `references/<language>.md` and follow, in order:

1. Its common steps: dependencies, the lock table and scheduling, the
   outbox table, the envelope and the configuration.
2. The section for the manifest's base: where the outbox, the relay and
   the event mapping live, and how the code that changes state hands its
   events over in the same transaction.
3. The part for the chosen broker: the sender and the topic or exchange.
4. For each event: the payload record, its mapping, and its entry in the
   AsyncAPI document.
5. The tests and the architecture rules of the reference.

On a modular base (`modular-monolith`), the base section of the reference
says what is set up once for the project and what is repeated for each
chosen module; the module's own base decides where its code goes.

## Safety

- Create new files freely. Before changing an existing file (the build
  file, configuration, use cases or services that must now hand over
  events, existing tests), show the diff and get confirmation.
- Never send to the broker from inside the business transaction. The only
  code that talks to the broker is the relay.
- Never edit an existing migration. Add a new one.
- Do not weaken an architecture rule to make the build pass.

## Verification

Run the full build as the language reference describes. The integration
test needs a container runtime: it starts the database and the broker,
changes state through the application and reads the event from the
broker. If no container runtime is available, say so and report the test
as not run.

With no events yet (see the language reference), there is no publisher
and no test that reads the broker: the build must pass with the outbox
migration applied, the application context starting with the relay, and
the test of the outbox and the architecture tests green. Say that the
test that reads the broker comes with the first event, through
`generate-domain-event`.

Another integration test, of the outbox alone, checks that a transaction
that is rolled back leaves no event.

The work is finished only when the build passes, including the test that
reads the broker when there is an event, and the architecture tests.

## Finish

Record the add-on with the chosen broker:

```bash
python3 <skill>/scripts/horreo_manifest.py add-addon messaging-publisher --set broker=<broker> --set outbox=true
```

If the user chose another format for the event types, add
`--set 'event-type=<format>'` to that command, in single quotes.

Summarise in three to five lines: the events published and their
destination, where the outbox and the relay live and how often the relay
runs, where the AsyncAPI document is, and a suggested next step (for
example `add-messaging-consumer` in the service that reacts to them).
