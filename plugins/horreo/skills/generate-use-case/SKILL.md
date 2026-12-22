---
name: generate-use-case
description: Generate a use case in an existing horreo project, with its input, its handler and its tests. Use when the user wants to add an operation, application service, command, query, interactor or business action to a service, for example "add a use case to cancel an order", "let a coupon be redeemed" or "add a query that lists a customer's orders". In hexagonal, clean or onion projects it writes the inbound port, the command or query record, the use case class, its bean with the transaction boundary and unit tests with in-memory fakes of the ports; in layered projects a service method; in vertical slice projects a new feature with its handler. Follows the cqrs add-on when applied. Requires a horreo.toml manifest.
license: Apache-2.0
metadata:
  version: "0.1.0"
---

# Generate use case

Adds one use case to a project: something the service does when asked,
either changing state (a command) or answering a question (a query). It
writes the entry point the base expects, the logic that orchestrates the
model, and the tests. The manifest is read, never changed.

`<skill>` stands for this skill's folder; `references/…` and `assets/…`
are relative to it. Commands run from the project root.

## When to use / when not to use

Use it when a project created or adopted with horreo needs a new
operation on a model that already exists.

Do not use it when:

- There is no `horreo.toml`. Offer `scaffold-project` for a new project or
  `adopt-project` for an existing one.
- The concept the operation works on does not exist yet. Run
  `generate-aggregate` first, then come back.
- The use case exists and only needs to be reachable over HTTP. Use
  `generate-endpoint`.
- Only the trigger is missing: the logic exists and must run when an
  event arrives. Use `generate-event-handler`, which writes the listener
  that calls it.

## Preconditions

1. Read [references/conventions.md](references/conventions.md) and
   [references/domain.md](references/domain.md).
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
5. Find out which add-ons shape the use case:

   ```bash
   python3 <skill>/scripts/horreo_manifest.py has-addon cqrs
   ```

   ```bash
   python3 <skill>/scripts/horreo_manifest.py has-addon persistence
   ```

   Exit code 0 means applied. `cqrs` decides the packages and names of
   commands and queries; `persistence` decides whether the use case gets
   a transaction boundary and what its tests run against.
6. **Event-sourced aggregates.** If `has-addon event-sourcing` gives 0,
   check whether the aggregate the use case changes is event sourced (it
   has `unsavedEvents()` and a `restore` that takes a list of events).
   This skill does not handle that yet, and following it would assign
   state directly, which the repository never stores, with a green
   build. Say so and stop. The operation needs, written by hand from the
   `add-event-sourcing` reference: an event recorded through `record`,
   its case in `apply`, its case in the codec with pinned JSON, and its
   case in the projector. A query use case is not affected: it reads the
   view.
7. The build must pass before anything changes. Run it as the language
   reference says.

## Inputs to ask the user

Ask in one round, offering the defaults.

| Input | Default | Notes |
|---|---|---|
| What it does | none | One sentence in business terms: "cancel an order", "list the open refunds of an order" |
| Name | verb + noun from that sentence | `CancelOrder`, `FindOpenRefunds` |
| Module | none | Only when the base is modular |
| Kind | command if it changes state (creates, changes or removes something), query if it only reads | State it back to the user; with `cqrs` it decides where the code goes. For a removal, confirm that the thing is deleted for good and not only marked |
| Works on | the aggregate named in the sentence | Must exist |
| Input | what the sentence needs | Ids and values the caller provides |
| Result | nothing for a command, or the id of what it created (a small result of its own only if the caller needs to know what it did); a read model for a query, or a list of them in a stated order | A list is returned whole. In pages only if the user asks for it |
| Rule involved | none | If the operation is not yet a method of the aggregate, what it must check |

Stop if a use case with that name already exists: say where it is. The
exception is a request to make it refuse duplicates, or to refuse them
also when two requests arrive at the same time: that changes the
existing use case, as *Rules about the whole set* in the reference shows.

Check the request against rule 4 of
[references/domain.md](references/domain.md). If it changes two different
aggregates, say so and ask whether to split it into a use case and a
reaction to an event, before writing anything.

## Steps

Load `references/<language>.md` and follow its common conventions and the
section for the manifest's base, in this order:

1. **The model first.** If the operation is not a method of the aggregate
   yet, add it there with its rule and its unit test. A rule the
   aggregate can check with its own state never goes in the use case.
   This changes an existing class: show the diff. The exception is a
   rule about the whole set, such as a unique code: one aggregate cannot
   see the others, so the use case checks it, as the reference shows.
2. **The entry point and the input**, in the form the base gives them.
3. **The logic.** A command loads the aggregate (or creates it), calls
   it and saves it, or removes it. A query reads and maps to its result.
   Nothing else.
4. **What it needs from outside.** Reuse existing repositories and ports.
   Add a finder to a repository only if this use case needs it, and then
   implement it everywhere the repository is implemented, test fakes
   included.
5. **Tests**, of the kind the reference gives the base: the successful
   path, each refusal the use case adds itself, and, when it loads
   something, the case where that does not exist. The aggregate's own
   rules are already covered by its tests.
6. **Wiring and transaction boundary**, as the reference says for the
   base.

On a modular base (`modular-monolith`), apply the section of the module's
own base inside the module package, with the differences the reference
lists for modules.

## Safety

- New files are created freely. Changing an existing class (a method on
  the aggregate, a finder on a repository, a bean in a configuration
  class, a method on a service) needs the diff shown and confirmation.
- Do not put a rule the aggregate could check in the use case to avoid
  touching the aggregate.
- Do not add framework annotations where the base forbids them, and do
  not weaken an architecture rule.
- One use case at a time. If the request holds several, list them, ask
  the inputs of all in one round and get each one confirmed. Then follow
  every step for one, with its tests and the architecture tests green,
  before starting the next. The full build runs once, after the last.
  If one cannot be finished, stop there: take out what it left half
  written, run the full build for the ones that are done, and say which
  were not written and why.

## Verification

Run the full build as the language reference describes. With
`persistence` it needs a container runtime; if none is available, say so
and report the integration tests as not run.

The work is finished only when the build passes, including the new tests
and the architecture tests.

## Finish

The manifest is not changed. Summarise in three to five lines: the use
case and where its pieces live, what was added to existing classes, how
it is tested, whether it is registered and transactional, and a
suggested next step: `generate-endpoint` to expose it over HTTP, or
`generate-domain-event` if others need to know that it happened.
