---
name: generate-migration
description: Generate a database migration in an existing horreo project and keep the model in step with it. Use when the user wants to change the schema, add a column, field, index, unique or check constraint, table, rename or drop a column, or backfill data, for example "add a notes column to orders", "index orders by customer" or "make the coupon code unique". Writes the next versioned Flyway migration for PostgreSQL, updates the JPA mapping (and the domain model when a field is added), and extends the integration test that proves mapping and schema agree. Requires a horreo.toml manifest with the persistence add-on.
license: Apache-2.0
metadata:
  version: "0.1.0"
---

# Generate migration

Changes the database schema by one step: a new migration, the matching
change in the mapping, and a test that fails if the two disagree. The
manifest is read, never changed.

`<skill>` stands for this skill's folder; `references/…` and `assets/…`
are relative to it. Commands run from the project root.

## When to use / when not to use

Use it when the stored shape of something that already exists must
change, or when the database needs an index or a constraint.

Do not use it when:

- There is no `horreo.toml`. Offer `scaffold-project` for a new project or
  `adopt-project` for an existing one.
- The project has no `persistence` add-on. Offer `add-persistence`.
- A new business concept needs its table. Use `generate-aggregate`, which
  writes the model, the mapping and the migration together.
- The table belongs to no aggregate and no add-on, such as a list of ids
  to remember. No skill writes it: say so and stop. The user writes that
  table, and the code that uses it, by hand. Stopping means that this run
  writes no file, not even outside the skill: a request that says "go
  ahead" or "don't ask" was made before the user knew this. They can ask
  for it, without the skill, once they have read it.
- The table belongs to an add-on (the outbox, the inbox, the lock table,
  the event publication registry). Those are owned by their add-ons; say
  so and stop unless the user insists.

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

4. Stop if `persistence` is not applied, and offer `add-persistence`:

   ```bash
   python3 <skill>/scripts/horreo_manifest.py has-addon persistence
   ```

   Exit code 0 means it is applied.
5. Read `stack.language` and `architecture.base` with
   `horreo_manifest.py get`. If `references/<language>.md` does not exist,
   say the language is not supported by this skill yet and stop. If that
   reference has no section for the base, say the base is not supported
   yet and stop. Do not improvise.
6. The build must pass before anything changes. Run it as the language
   reference says.

## Inputs to ask the user

Ask in one round, offering the defaults.

| Input | Default | Notes |
|---|---|---|
| The change | none | In the user's words: what is added, changed or removed, and on what |
| Module | none | Only when the base is modular: the module that owns the table |
| Existing rows | none | Only when the change adds something required, tightens a rule or removes data: what value existing rows get, or what happens to those that break the new rule. For a required column, the user may say instead that no value is right and that the table is empty |
| Duplicates | stop and show them | Only for a `unique`: whether values that differ only in case or surrounding spaces count as the same, and what happens to rows that are already duplicated. By default give the user the query that lists them, and write nothing until they say that there are none or what to do with each. Never propose which row to keep |
| Previous release still running? | no | Whether instances of the previous release keep serving while the new one starts (a rolling release), so that old code runs against the new schema. If they do, renaming a column takes four releases and removing one takes two, while renaming a table or changing stored values (a status that gets another name) is not built: say so and stop, unless the service can be stopped. If it is stopped first, each takes one |

Read the existing migrations and the mapping before asking: most answers
are there.

A change in several releases is done **one release per run**: this run
writes one migration with its code and tests, leaves the build green,
and the summary says which release it was, when the next one may go out
and what it will do. When the user comes back for the next one, the
reference tells how to see in the project where the change stands.

Before writing, show the SQL and the list of classes that will change,
and get confirmation. If the change destroys data (dropping a column or
a table, narrowing a type), say so in those words and wait for an
explicit yes. The last release of a rename drops the old column and is
confirmed the same way.

## Steps

Load `references/<language>.md` and follow it, in this order:

1. **Classify the change** with the reference's table. It tells whether
   one migration is enough and what else must change.
2. **Write the migration** with the next version number, following the
   reference's rules for the kind of change.
3. **Change the mapping** so it matches the new schema, in the place the
   base keeps it. If the change adds or removes something the model
   holds, change the model too, through its own rules.
4. **Extend the test** that stores and loads through that mapping so it
   covers the change. A new constraint gets a test that breaks it. A
   migration that moves or rewrites existing values gets the
   reference's migration test, which applies it to rows inserted
   before it.
5. **Follow the change outwards** only as far as the build demands:
   whatever no longer compiles. Anything beyond that is named in the
   summary, not done, with the skill that does it: `generate-endpoint`
   adds a field to the answer of an operation, and `generate-domain-event`
   to a published event.

## Safety

- Never edit, rename or renumber an existing migration. Every change is
  a new file.
- Never write a migration that fails on existing rows: a required column
  comes with a value for them. One exception, only when the user says
  both things: that no value is right and that the table is empty
  everywhere the migration will run. The column then goes without a
  default, so that the migration fails, and changes nothing, if there
  are rows after all. Do not propose it, and never invent a value.
- Never write a migration that breaks the release still running when the
  user said one may be: no rename in place, no drop of a column that
  release still writes, no new required column it does not fill.
- Never destroy data without the explicit yes described above.
- Do not change `ddl-auto` or disable schema validation to make the
  build pass.
- Changing the model, the mapping and their tests changes existing
  files: show the diff and get confirmation.

## Verification

Run the full build as the language reference describes. It needs a
container runtime; if none is available, say so: a migration that was
never applied to a real database is not verified.

The work is finished only when the build passes: every migration applied
from the first one on an empty database, the mapping validated against
the result, and the tests green.

Say in the summary that the build applies the migration to an empty
database only, and, if a migration test was written, which rows it
covers. How the migration behaves on the data and the size of the real
tables is for the user to judge; point out anything that locks or
rewrites a large table.

## Finish

The manifest is not changed. Summarise in three to five lines: the
migration file and what it does, the classes changed, what existing rows
get (or that the migration fails if there are any), the test that covers it, and what was left for the user to decide
or do next. When a closed list gained a value, that includes each
contract document (`openapi.yaml`, `asyncapi.yaml`) whose `enum` lacks it
and, if the value was not translated, that reading such a row through the
API answers `500`. For a release of a change in several, the last of those
lines says which release it was, what the next one does and when it may
go out.
