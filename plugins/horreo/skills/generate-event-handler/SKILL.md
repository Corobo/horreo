---
name: generate-event-handler
description: Generate a handler that reacts to an event in an existing horreo project. Use when the user wants to subscribe to, consume, listen to or react to an event, message, topic or queue, for example "when an order is placed, reserve the stock", "handle the PaymentReceived event from payments-service" or "listen to order events on Kafka". Writes the idempotent listener backed by the inbox, the payload record with only the fields the project reads, the subscription with its retries and dead letters for Kafka or RabbitMQ, the AsyncAPI entry and the integration test that delivers the event twice. In a modular monolith it can instead listen to another module's public event. Requires a horreo.toml manifest; events from other services need the messaging-consumer add-on.
license: Apache-2.0
metadata:
  version: "0.1.0"
---

# Generate event handler

Makes the project react to one event: the entry point that receives it,
processing of each event id once, on top of at-least-once delivery, the
call to the use case that does the work, and the tests. The manifest is
read, never changed.

`<skill>` stands for this skill's folder; `references/…` and `assets/…`
are relative to it. Commands run from the project root.

## When to use / when not to use

Use it when something must happen in the project because something
happened elsewhere: in another service, which published an event to the
broker, or in another module of the same modular monolith.

Do not use it when:

- There is no `horreo.toml`. Offer `scaffold-project` for a new project or
  `adopt-project` for an existing one.
- The event comes from another service and the project has no
  `messaging-consumer` add-on. Offer `add-messaging-consumer`: it creates
  the inbox, the envelope reader and the retry setup this skill uses.
- The project is the one that must publish the event. Use
  `generate-domain-event`.
- The reaction is to keep a read model of another service's data and the
  project has no read model for it yet. Use `add-projections`.

## Preconditions

1. Read [references/conventions.md](references/conventions.md).
2. Check that Python 3.11 or newer is available (`python3 --version`). If
   it is not, read the manifest by hand as described in
   [references/manifest.md](references/manifest.md), and say so in the
   summary.
3. Validate the manifest and stop on any problem:

   ```bash
   python3 <skill>/scripts/horreo_manifest.py validate
   ```

4. Read `stack.language` and `architecture.base` with
   `horreo_manifest.py get`. If `references/<language>.md` does not exist,
   say the language is not supported by this skill yet and stop. If that
   reference has no section for the base, say the base is not supported
   yet and stop. Do not improvise.
5. Decide where the event comes from, asking the user if the request
   does not say:

   | Origin | Needs | Result |
   |---|---|---|
   | Another service | The `messaging-consumer` add-on | A listener on the broker, deduplicated by the inbox |
   | Another module of this application (modular base only) | Nothing | A listener of the module's public event, in process |

   For the first row, check the add-on and read its broker:

   ```bash
   python3 <skill>/scripts/horreo_manifest.py has-addon messaging-consumer
   ```

   ```bash
   python3 <skill>/scripts/horreo_manifest.py get addons.messaging-consumer.broker
   ```

   Exit code 1 from `has-addon` means there is nothing to receive with:
   stop and offer the skill `add-messaging-consumer`, by that name.
6. The build must pass before anything changes. Run it as the language
   reference says.

## Inputs to ask the user

Ask in one round. An event from another service is a contract owned by
its publisher, and its destination, its type string and its fields come
from that contract, never from a guess. The format of the type string is
the publisher's choice, which this project cannot know. The contract is
one of:

- **The publisher's AsyncAPI document**, given as a path: in the same
  repository (for example
  `services/<publisher>/src/main/resources/asyncapi.yaml`) or anywhere
  else the user can point to. Read it: the destination is the channel's
  `address`, the type string is the message's `name` under
  `components.messages`, and the fields and their types are the
  schema of its `data`.
- **The contract as the user states it**: the destination, the type
  string and the fields with their types.
- **A sample message** as the publisher sends it.

If the request gives none of them, ask for the path to the publisher's
AsyncAPI document and stop until you have it. Write nothing that the
contract does not give.

| Input | Default | Notes |
|---|---|---|
| The publisher's contract | none | One of the three above; for a module event, nothing |
| The event | none | Its type string and version from the contract, for example `com.acme.orders.order-placed.v1` |
| Where it arrives | none | The publisher's topic or exchange, from the contract |
| Its payload | none | From the contract. Only the fields the reaction reads are kept, with the contract's names and types |
| Module | none | Only when the base is modular: the module that reacts |
| The reaction | none | The existing use case to call, and how the payload maps to its input |

Stop if the event is already handled for this consumer: say where. An
event that only feeds a projection is not handled yet. On a base with one
listener for each source, call the use case in the `case` that feeds the
projection, and add to the payload record the fields it lacks. On
`vertical-slice` the reaction is a feature with a listener of its own.

If the reaction has no use case yet, stop and offer `generate-use-case`
for it (and `generate-aggregate` if what it works on does not exist),
then continue here. A listener only translates and delegates.

## Steps

Load `references/<language>.md` and follow its common conventions and the
section for the manifest's base, in this order:

1. **The payload**: a record with only the fields the reaction reads.
2. **The subscription**, only if the project does not consume from that
   source yet: the destination names, the subscription with its retries
   and its dead-letter destination, as the reference says for the
   broker.
3. **The listener**: read the envelope, record the event in the inbox
   and call the use case in one transaction, so that a redelivery is
   skipped and a failure is retried. Add to the listener of the source
   if the base has one per source.
4. **The contract document**: the event as received, with the fields
   this project reads.
5. **Tests**: an event id delivered twice has its effect once; a message
   that cannot be read ends in the dead-letter destination.

On a modular base (`modular-monolith`), the reference says how to listen
to another module's public event: there is no payload record, no
subscription, no inbox and no contract document, and its test performs
the operation in the publishing module and waits for the effect. An
event from another service follows the section of the module's own
base.

## Safety

- Adding an event to an existing listener, the destination names, the
  messaging configuration, the contract document and the test container
  setup all change existing files. Show the diffs and get confirmation.
- No business logic in the listener: no decisions, no repository access.
- Never acknowledge an event whose work failed, and never do the work
  outside the transaction that records it in the inbox.
- Do not depend on the publisher's code or on fields the reaction does
  not read.
- Do not weaken an architecture rule.

## Verification

Run the full build as the language reference describes. It needs a
container runtime for the database and the broker; if none is available,
say so and report the integration tests as not run.

The work is finished only when the build passes, including the test that
delivers the event twice (for a module event, the test that crosses the
modules) and the architecture tests.

## Finish

The manifest is not changed. Summarise in three to five lines: the event
and the use case it triggers, the listener and the destination it reads
from, what happens to failures (retries, dead-letter destination), the
tests added, the fields that the contract does not say always come, if it
has no list of required fields, and anything the user must arrange
outside the project, such as the publisher's topic existing in each environment.
