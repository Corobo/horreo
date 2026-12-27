---
name: generate-domain-event
description: Generate an event for something that happened in an existing horreo project and publish it. Use when the user wants to add a domain event, integration event, notification to other services or modules, or says that others need to know when something happens, for example "publish an OrderShipped event", "emit an event when a coupon is redeemed" or "notify the inventory module when an order is placed". Records the event in the aggregate, maps it to a versioned payload in the CloudEvents envelope, appends it to the transactional outbox for Kafka or RabbitMQ, updates the AsyncAPI contract and writes the tests. In a modular monolith it can instead publish a public module event. Requires a horreo.toml manifest; events for other services need the messaging-publisher add-on.
license: Apache-2.0
metadata:
  version: "0.1.0"
---

# Generate domain event

Adds an event, or several: a fact that an operation of the project
produces and that someone else needs to know about. It writes the event
where the model records it, the versioned contract that leaves the
service, the mapping between the two, and the tests. The manifest is
read, never changed.

`<skill>` stands for this skill's folder; `references/…` and `assets/…`
are relative to it. Commands run from the project root.

## When to use / when not to use

Use it when an operation that already exists must announce what it did:
to other services through the broker, or to other modules of the same
modular monolith. Also when an event that other services already receive
must carry one more field.

Do not use it when:

- There is no `horreo.toml`. Offer `scaffold-project` for a new project or
  `adopt-project` for an existing one.
- The operation that produces the event does not exist. Run
  `generate-use-case` first.
- The project must react to an event published by someone else. Use
  `generate-event-handler`.
- The event is for other services and the project has no
  `messaging-publisher` add-on. Offer `add-messaging-publisher`: it
  creates the outbox, the relay and the envelope this skill writes to.

## Preconditions

1. Read [references/conventions.md](references/conventions.md) and rule 6
   of [references/domain.md](references/domain.md).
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
5. Decide who the event is for, asking the user if the request does not
   say:

   | Audience | Needs | Result |
   |---|---|---|
   | Other services | The `messaging-publisher` add-on | An integration event through the outbox and the broker |
   | Other modules of this application (modular base only) | Nothing | A public event of the module, delivered in process |

   For the first row, check the add-on and read its options:

   ```bash
   python3 <skill>/scripts/horreo_manifest.py has-addon messaging-publisher
   ```

   ```bash
   python3 <skill>/scripts/horreo_manifest.py get addons.messaging-publisher.broker
   ```

   ```bash
   python3 <skill>/scripts/horreo_manifest.py get addons.messaging-publisher.event-type
   ```

   The last one exits 1 when no format is recorded. The types the service
   already publishes decide then, and the default format only when there
   are none.

   Exit code 1 from `has-addon` on a base that is not modular means there
   is nowhere to publish: stop and offer the skill
   `add-messaging-publisher`, by that name.
6. **Event-sourced aggregates.** If `has-addon event-sourcing` gives 0
   and the aggregate is event sourced (it has `unsavedEvents()` and a
   `restore` that takes a list of events), this skill does not handle it
   yet: say so and stop. A new event there also needs its case in
   `apply`, in the codec with pinned JSON and in the projector, as the
   `add-event-sourcing` reference shows; publishing an event it already
   records only needs the outbox mapping of this skill's reference.
7. The build must pass before anything changes. Run it as the language
   reference says.

## Inputs to ask the user

Ask in one round, offering the defaults. With several events, the same
round covers them all.

| Input | Default | Notes |
|---|---|---|
| What happened | none | A fact in the past tense: "an order was shipped" |
| Name | noun + past participle | `OrderShipped` |
| Module | none | Only when the base is modular |
| Audience | other services | See the table above; both are possible on a modular base |
| Produced by | the operation named in the request | The existing method of the aggregate, service or handler after which the event is true |
| Data | the id, when it happened, and what a receiver cannot know otherwise | Keep it small: every field is a promise to the receivers |

Stop if an event with that name already exists for the aggregate: say
where it is. The exception is an event for other services that must
carry one more field: the user says the field, its type and where its
value comes from, and you do what *One more field in a published event*
in the reference says, and nothing else. A field removed or renamed, or
one whose type or meaning changes, is a new version of the event, and the
reference says how to add it.

Two other changes to a published event are made by hand, not by this
skill, and neither needs a new version by itself:

- **One more value in a closed list**, such as a new reason. It stays in
  the same version if the services that receive the event accept it:
  their contracts have to be read first.
- **A second operation that publishes the event**, with the same fields.

For either one, write nothing: say where the event is, that the change is
made by hand and, for a new value, what decides whether the version stays.

Show each event back (name, type string, payload fields, destination) and
get confirmation before writing: once published, others depend on it.

## Steps

Load `references/<language>.md` and follow its common conventions and the
section for the manifest's base, in this order:

1. **Record the fact** where the base says: in the aggregate, at the
   point where the operation succeeds, or in the service or handler that
   performs it.
2. **Hand it over** in the same transaction as the state change. If this
   is the first event of the aggregate, this creates the piece that
   carries events out and changes the operations that record an event.
3. **The contract.** A versioned payload with plain types, the event
   type string, and the destination, named as the reference says.
4. **The mapping** from the fact to the payload, in the place the base
   gives to code that talks to the outside.
5. **The contract document.** Add the message and its schema to the
   event contract document the add-on maintains, matching the payload
   exactly.
6. **Tests**: that the operation records the event, that the event
   leaves in the envelope with the right type, key and payload, and, only
   for one more field in a published event, the unit test of the payload
   that reads the contract document.

On a modular base (`modular-monolith`), the reference says what a public
module event is and how it differs: steps 3 and 5 do not apply to it,
and its test observes the event in process instead of reading a broker.
An event for other services follows the section of the module's own
base.

## Safety

- The first event of an aggregate changes existing classes: the
  aggregate, the operations that record the event, their wiring and their
  tests. Show all of it as one diff and get confirmation.
- Never change the fields or the meaning of a payload that is already
  published. One more field, as the exception above adds it, leaves them
  as they are; a field removed, renamed or changed is a new version next
  to the old one. One more value in a closed list is not, by itself, but
  it is made by hand (*Inputs to ask the user*).
- The event is handed over inside the transaction of the state change,
  never after it and never directly to the broker. That guarantee counts
  on the change being stored in the same database as the outbox: with the
  model in another store, a commit that fails can leave the change made
  and the event lost.
- The model does not learn about payloads, envelopes or brokers.
- One event at a time. If the request holds several, ask the inputs of
  all in one round and get each one confirmed. Then follow every step for
  one, with its tests and the architecture tests green, before starting
  the next. Two events that are the two results of one operation (a
  coupon is redeemed or refused) are one item: write them together. The
  full build runs once, after the last.
  If one cannot be finished, stop there: take out what it left half
  written, run the full build for the ones that are done, and say which
  were not written and why.
- Do not weaken an architecture rule.

## Verification

Run the full build as the language reference describes. It needs a
container runtime for the database and the broker; if none is available,
say so and report the integration tests as not run.

The work is finished only when the build passes, including the test that
reads the event from the broker (or, for a module event, the test that
observes it) and the architecture tests.

## Finish

The manifest is not changed. Summarise in three to five lines: each event
and what produces it, its type string and destination, the classes
changed to hand it over, the tests added, and a suggested next step:
`generate-event-handler` in the project or module that must react to it.
