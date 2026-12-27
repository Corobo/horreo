---
name: add-saga
description: Experimental. Add an orchestrated saga (process manager) to an existing hexagonal horreo project. Use when a business process spans several services and a failure in a later step must undo the earlier ones with compensations, for example "reserve stock, then charge the payment, and release the stock if the payment fails", or when the user mentions saga, orchestration, process manager, distributed transaction or compensating action. The saga is a framework-free state machine in the domain, started by the event that begins the process, sending commands through the transactional outbox and reading replies through the inbox, with an optimistic lock on its state. Kafka only. Requires the messaging-consumer and messaging-publisher add-ons and a horreo.toml manifest.
license: Apache-2.0
metadata:
  version: "0.1.0"
---

# Add a saga

**Experimental.** Adds one orchestrated saga: a state machine in the
domain that takes a process through the services that take part in it,
step by step, and sends compensations for the steps already done when
a later one fails, a participant does not answer in time, or the
aggregate is cancelled meanwhile. Commands go out through the outbox in the same
transaction as the saga's new state; replies come in through the inbox,
each once. Records the `saga` add-on in `horreo.toml`. The design is in
horreo's ADR 0020.

`<skill>` stands for this skill's folder; `references/…` is relative to
it. Commands run from the project root.

## When to use / when not to use

Use it when this service must coordinate a process whose steps are
done by other services, and the process has a defined way to undo
each step.

Do not use it when:

- There is no `horreo.toml`. Offer `scaffold-project` or `adopt-project`.
- Every step happens in this service. One use case and one transaction
  are enough.
- The services only need to react to each other's events, with nobody
  in charge of the outcome. That is choreography: `generate-event-handler`
  and `generate-domain-event` on each side.
- A step cannot be undone. Say so: a saga cannot compensate it, so it
  must be the last step, and it gets no deadline. Ask what should happen
  if the aggregate is cancelled while that step runs: the saga cannot
  undo it then either.
- The project is being scaffolded and has no event to start the saga
  yet. Apply it once the starting event is published
  (`generate-domain-event`).

Tell the user up front that this add-on is **experimental**: one
example of the repository uses it and is built continuously, but known
gaps remain (listed in the reference).

## Preconditions

1. Read [references/conventions.md](references/conventions.md),
   [references/domain.md](references/domain.md) and
   [references/java/messaging.md](references/java/messaging.md). They
   apply to everything this skill writes.
2. Check that Python 3.11 or newer is available (`python3 --version`). If
   it is not, do every manifest step by hand as described in
   [references/manifest.md](references/manifest.md), and say so in the
   summary.
3. Validate the manifest and stop on any problem:

   ```bash
   python3 <skill>/scripts/horreo_manifest.py validate
   ```

4. Check whether the add-on is already applied:

   ```bash
   python3 <skill>/scripts/horreo_manifest.py has-addon saga
   ```

   Exit code 0 means a saga exists. If the user wants another one,
   follow the reference for it and skip the `add-addon` command in
   *Finish*. Stop if a saga with the same name exists.
5. Check the requirements with `has-addon`: `messaging-publisher` (the
   commands go through the outbox) and `messaging-consumer` (the replies
   come through the inbox). For each one missing, the reply says what the
   saga needs it for, as in those brackets, and asks to run the skill
   `add-messaging-publisher` or `add-messaging-consumer`, not to apply
   the add-on. Stop until both are applied.
6. Read `stack.language`, `architecture.base` and the brokers of both
   add-ons with `horreo_manifest.py get`. If `references/<language>.md`
   does not exist, or it has no section for the base or the broker, say
   it is not supported yet and stop. Do not improvise.
7. Check `has-addon scheduled-jobs`: the deadlines of the steps need it.
   If it is missing, say that without it a participant that never answers
   leaves the saga waiting, and offer `add-scheduled-jobs`. If the user
   prefers to go on without it, leave the deadlines out, as the reference
   says, and do not ask for them.
8. Run the build as the language reference says. It must pass before
   anything changes.

## Inputs to ask the user

The catalog defines no options for `saga`. Open the round by saying
that the add-on is experimental, then ask:

| Input | Default | Notes |
|---|---|---|
| Name | none | The process, as a noun: `OrderFulfilment`. The saga class gets a `Saga` suffix |
| Starting event | none | The event that begins the process, its type and topic, and the aggregate it is about. The aggregate's id is the saga's id |
| Steps | none | In order: the participant (service), the command sent, the replies that mean success and failure, and the data the command carries |
| Compensations | none | For each step, the last one included: the command that undoes it. The success of the last step may arrive after its deadline or after the aggregate was cancelled |
| Deadlines | 5 minutes a step | How long each participant has to answer before the saga gives up on it. Longer than the outages of the broker or of this service the user expects |
| Outcome | none | What happens to this service's aggregate when the saga ends, on success **and** on failure (the order is confirmed; the order is cancelled with a new reason). Check what else acts on that aggregate's state, such as a job that expires pending orders: a success that changes nothing may be undone by it, and a job that cancels after a time must wait longer than all the deadlines together (agree the new value) |
| Cancellation | the aggregate's own event | The event that says the aggregate was cancelled by somebody else while the saga runs; the saga then undoes the steps done. Ask whether it may still be cancelled after the success: if it may, the saga undoes everything. Nothing if nobody else can cancel it. If the aggregate has no version and is not event-sourced, tell the user what the reference says about two changes at the same moment and recommend `generate-migration` first |
| Contracts | the receivers' names | Command types and topics are owned by the participants; ask for them, or propose names and say the participants must agree. Every reply must carry the saga's id in its payload (`orderId`) |

Before writing, show the saga back as a table of steps: for each step,
the command, the replies, the next step on each reply, the deadline and
the compensations sent on a failure, on a cancellation and on a success
that arrives too late. Then the outcome on each final step.
This is the cheapest moment to correct a misunderstanding.

## Steps

Load `references/<language>.md` and follow, in order:

1. The consumer pieces the saga needs that may still be missing.
2. The saga's table.
3. The domain: the steps, the commands, the saga's state machine and
   the aggregate's outcome, with its event.
4. The application: one inbound port to start it, one per participant's
   replies and one for the cancellation of the aggregate, the outbound
   ports for its state and its commands, and the use cases.
5. The adapters: the listener, the outbox adapter of the commands and
   the storage of the saga's state; then the wiring.
6. The job that gives up on the steps past their deadline.
7. The tests of each layer, including a run through the broker that
   plays the participants.
8. The AsyncAPI document: the commands sent and the replies read.

## Safety

- New files can be created freely. Before changing an existing file
  (the configuration classes, `Destinations`, the aggregate, its enums
  and events, the test configuration), show the diff and get confirmation.
- Existing use cases must not change. If following the reference seems
  to need it, stop and ask.
- Never edit an existing migration. Add a new one.
- Do not add steps, compensations or replies the user did not agree,
  and do not weaken an architecture rule to make the build pass.

## Verification

Run the full build as the language reference describes. The tests walk
every path of the state machine, ignore a reply that does not fit the
current step, compensate a success that arrives too late, refuse a stale
update of the saga's state, and run the process through the broker with
a failing step, its compensation, a duplicate reply and a cancellation
between two steps and during the last reply. If no container runtime is
available, say so and report the integration tests as not run.

The work is finished only when the build passes, including those tests
and the architecture tests.

## Finish

Record the add-on (only the first time; see *Preconditions*):

```bash
python3 <skill>/scripts/horreo_manifest.py add-addon saga
```

Summarise in three to five lines: the saga and its steps, the
compensations, the commands and topics the participants must provide,
the deadlines (or that a participant that never answers leaves the saga
waiting, if they were left out), what happens when the aggregate is
cancelled meanwhile, that the saga does not wait for the answer to a
compensation, which the participant must make succeed, the fields other
than the saga's id that the contract does not say always come, if it has
no list of required fields, and that the add-on is experimental.
