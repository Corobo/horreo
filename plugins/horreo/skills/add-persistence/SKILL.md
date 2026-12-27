---
name: add-persistence
description: Add relational persistence to an existing horreo project. Use when the user wants to store aggregates or entities in a database, add repositories, JPA or Spring Data, PostgreSQL, Flyway migrations, transactions, or integration tests with Testcontainers. In hexagonal projects it implements the outbound repository ports in a persistence adapter and keeps the domain free of JPA. Requires a horreo.toml manifest.
license: Apache-2.0
metadata:
  version: "0.1.0"
---

# Add persistence

Adds a relational database to a project: the driver and migrations, the
transaction setup, an integration-test database in a container and, for
the model that already exists, the repositories that store it. Records the
`persistence` add-on in `horreo.toml`.

`<skill>` stands for this skill's folder; `references/…` and `assets/…`
are relative to it. Commands run from the project root.

## When to use / when not to use

Use it when a project created or adopted with horreo needs to store state
in a database.

Do not use it when:

- There is no `horreo.toml`. Offer `scaffold-project` for a new project or
  `adopt-project` for an existing one.
- The project only needs a new table or repository and `persistence` is
  already applied. Use `generate-aggregate` for a new concept of the
  model and `generate-migration` to change a table that exists. A table
  that belongs to no aggregate and no add-on is written by hand.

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

4. Stop if the add-on is already applied. The reply says that
   `horreo.toml` already lists `persistence` and names the skills to run
   next: `generate-migration` to change a table, `generate-aggregate` to
   store something new:

   ```bash
   python3 <skill>/scripts/horreo_manifest.py has-addon persistence
   ```

   Exit code 0 means it is applied.

   On a modular base (`modular-monolith`) an applied add-on only means
   that its project-wide part is done. Ask which modules still lack the
   capability; if there are any, apply only the per-module part of the
   reference to them and skip the `add-addon` command in *Finish*. Stop
   only when no module is left.
5. Read `stack.language` and `architecture.base` with
   `horreo_manifest.py get`. If `references/<language>.md` does not exist,
   say the language is not supported by this skill yet and stop. If that
   reference has no section for the base, say the base is not supported
   yet and stop. Do not improvise.
6. The build must pass before anything changes, so that a failure later
   can be attributed to this skill. Run it as the language reference says.

## Inputs to ask the user

Ask in one round, offering the defaults.

| Input | Default | Notes |
|---|---|---|
| Database | `postgresql` | The only value in the catalog today |
| Migrations | `flyway` | The only value in the catalog today |
| What to persist | every aggregate or entity that has no storage yet | List what you found in the code and let the user remove items |
| Modules | every module | Only when the base is modular: the modules that get this capability |

If the project has no model yet, say that only the infrastructure will be
added and that `generate-aggregate` creates persisted aggregates later.

## Steps

Load `references/<language>.md` and follow, in order:

1. Its common steps: dependencies, configuration, the test database and
   the build setting it describes.
2. The section for the manifest's base: where repositories, mappings and
   transactions go.
3. For each item the user chose to persist: one migration, the mapping and
   the repository, and an integration test against the container
   database.
4. The architecture rules of the section, appended to the existing
   architecture test.
5. The project's README, where the reference says how running the
   application changes now that it needs a database.

On a modular base (`modular-monolith`), the base section of the reference
says what is set up once for the project and what is repeated for each
chosen module; the module's own base decides where its code goes.

## Safety

- Create new files freely. Before changing an existing file (the build
  file, the configuration, an existing class or test), show the diff and
  get confirmation.
- Never change the domain model to suit the database in `hexagonal`: the
  mapping lives in the adapter. In `layered` the model classes gain
  mapping annotations only.
- Never edit an existing migration. Add a new one.
- Do not weaken an architecture rule to make the build pass.

## Verification

Run the full build as the language reference describes. It needs a
container runtime for the integration tests; if none is available, say so
and report the tests as not run instead of skipping them silently.

The work is finished only when the build passes, including the new
integration tests and the architecture tests.

## Finish

Record the add-on with the options the user chose:

```bash
python3 <skill>/scripts/horreo_manifest.py add-addon persistence --set database=postgresql --set migrations=flyway
```

Summarise in three to five lines: what was persisted and where the
mappings and repositories live, the migrations added, how the integration
tests get their database, and a suggested next step (for example
`add-rest-api`, or `generate-aggregate` if there was no model yet). If an
aggregate stored here has operations that change it, say that two
requests changing the same one at the same moment both succeed and one
change is lost, and that `generate-migration` adds the version that
refuses the second.
