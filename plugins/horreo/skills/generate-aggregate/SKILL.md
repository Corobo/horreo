---
name: generate-aggregate
description: Generate a domain aggregate or entity in an existing horreo project, with its value objects, its repository and its tests. Use when the user wants to add a new aggregate, aggregate root, entity, domain object, model class or business concept with rules (DDD tactical modelling), for example "add a Shipment aggregate" or "model coupons". Places each piece where the project's base expects it (hexagonal, clean, onion, layered, vertical slice, or a module of a modular monolith) and, when the persistence add-on is applied, also writes the JPA mapping, the Flyway migration and an integration test. Requires a horreo.toml manifest.
license: Apache-2.0
metadata:
  version: "0.1.0"
---

# Generate aggregate

Adds one aggregate to a project: the root that enforces its rules, its
value objects and exceptions, the repository that stores it and the tests
of each piece. With the `persistence` add-on it is also mapped to a table
created by a migration. The manifest is read, never changed.

`<skill>` stands for this skill's folder; `references/…` and `assets/…`
are relative to it. Commands run from the project root.

## When to use / when not to use

Use it when a project created or adopted with horreo needs a new business
concept that has identity and rules.

Do not use it when:

- There is no `horreo.toml`. Offer `scaffold-project` for a new project or
  `adopt-project` for an existing one.
- The concept already exists and needs one more operation. That is
  `generate-use-case`, which adds the method to the aggregate.
- Only the schema changes (a column, an index). Use `generate-migration`.
- The data is a read model fed by events of another service. Use
  `add-projections`.

## Preconditions

1. Read [references/conventions.md](references/conventions.md) and
   [references/domain.md](references/domain.md). The second one decides
   how the aggregate is modelled.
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
5. Find out whether the aggregate will be stored:

   ```bash
   python3 <skill>/scripts/horreo_manifest.py has-addon persistence
   ```

   Exit code 0 means it is applied. Without it, this skill writes the
   model, its repository contract where the base has one, and the unit
   tests, and nothing stores the aggregate until `add-persistence` is
   applied. In that case, tell the user before starting.
6. The build must pass before anything changes, so that a failure later
   can be attributed to this skill. Run it as the language reference says.

## Inputs to ask the user

Ask in one round. The questions in *What to ask the user* of
[references/domain.md](references/domain.md) are the core of it.

| Input | Default | Notes |
|---|---|---|
| Name | none | Singular noun in the language of the business: `Shipment`, `Coupon` |
| Module | none | Only when the base is modular: the module the aggregate belongs to |
| Identity | a generated UUID | Or a natural key the business already uses, such as a SKU |
| How it comes to exist | none | The business verb for creating it: an order is *placed*, a coupon is *issued* |
| What it holds | none | Attributes, and parts that cannot exist without the root |
| Rules | none | What must always be true and what is not allowed. Ask once if the user gave only fields |
| Operations | creation only | What happens to it after it is created. Each becomes a method of the root |
| Simultaneous changes | refused, with a version column | Only with `persistence`. Of two requests that change the same one at the same moment, the second fails and its caller tries again; without the version both succeed and one change is lost without an error. Say it when showing the model, and leave the version out only if the user asks |
| Where it lives | the reference's default for the base | Only on bases that offer a choice, such as a feature or a shared concept |

Stop if a class with that name already exists anywhere in the main
sources (search for the file `<Name>` with the language's extension): say
where it is and offer `generate-use-case` to add behaviour to it.

Before writing, show the model back as a short outline (root, value
objects, rules, operations, table, and that simultaneous changes are
refused) and get confirmation. This is the
cheapest moment to correct a misunderstanding.

## Steps

Load `references/<language>.md` and follow its common conventions and the
section for the manifest's base, in this order:

1. **The model.** The root with its creation rule and its operations, its
   value objects and its exceptions. Every rule the user stated is
   enforced by the root or by a value object.
2. **Unit tests of the model.** At least one test per rule, showing that
   the rule holds and that breaking it is refused. No framework.
3. **The repository**, in the form the base gives it, with the methods
   needed to save the aggregate and load it by id. No finder is added
   until a use case needs it.
4. **Storage**, only with `persistence`: the mapping, one migration that
   creates the tables with the constraints the rules imply, and an
   integration test that saves and loads the aggregate against the
   container database.
5. **Architecture rules.** Nothing is added. If the existing architecture
   test fails, the new code is in the wrong place: move it.

On a modular base (`modular-monolith`), apply the section of the module's
own base inside the module package, with the differences the reference
lists for modules.

## Safety

- This skill only creates new files. If following it seems to require
  changing an existing one, stop and ask.
- Mapping the new exceptions to HTTP statuses, and the conflict of a
  version, is not done here: `generate-endpoint` does it when an
  operation is exposed. Say so in the summary.
- Never edit an existing migration. Add a new one.
- One aggregate at a time. If the request holds several, ask the inputs
  of all in one round and get the outline of each confirmed. Then follow
  every step for one, with its own migration and with its tests and the
  architecture tests green, before starting the next. The full build
  runs once, after the last.
  If one cannot be finished, stop there: take out what it left half
  written, run the full build for the ones that are done, and say which
  were not written and why.
- Do not weaken an architecture rule, and do not add framework or
  persistence annotations to code the base keeps free of them.
- Do not add operations, fields or events the user did not ask for.

## Verification

Run the full build as the language reference describes. With
`persistence` it needs a container runtime; if none is available, say so
and report the integration tests as not run instead of skipping them
silently.

The work is finished only when the build passes, including the new unit
tests, the new integration test and the architecture tests.

## Finish

The manifest is not changed. Summarise in three to five lines: the
aggregate and where its pieces live, the rules it enforces, the migration
added (or that nothing stores it yet), and a suggested next step:
`generate-use-case` for the first use case that works on it. Without
`persistence`, the reply names both skills to run: `add-persistence`,
which stores it, and `generate-use-case`.
