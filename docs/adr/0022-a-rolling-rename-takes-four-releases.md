# 0022. A rename under a rolling release takes four releases

Status: accepted

## Context

`generate-migration` could add a column and a constraint. Renames and
removals were listed under "Not built yet", with a three-step outline
for the case where the previous release keeps running: add the new
column and "write both and read the new one", then stop writing the
old one, then drop it.

That outline does not hold. Flyway is run by the application, so the
migrations of a release are applied when its first instance starts,
while instances of the release before it keep serving. So two things
are true during every rollout:

- the migration of release N must leave the SQL of release N-1 working;
- the code of release N meets rows that release N-1 writes at the same
  time.

Reading the new column in the first release breaks the second rule: an
instance without the change inserts a row and leaves the new column
empty, and an instance with the change then reads nothing. A release
that both stops writing the old column and drops it breaks the first:
the release before it still names the column in its inserts.

The other open question was how the user learns that a migration keeps
existing rows. The build applies every migration to an empty database
before any test runs, so the skill could only say "verified on an empty
database".

## Decision

**One step when the service is stopped during the deploy, four releases
when it is not.** The skill asks whether instances of the previous
release keep serving while the new one starts. If they do not, a rename
is `alter table … rename column` with the mapping changed in the same
step, and a drop is one migration with the code that stops using the
column.

**The four releases are expand, switch, stop writing and contract.**

1. *Expand*: the new column is added without constraints and filled
   from the old one; the code writes both and reads the old one.
2. *Switch*: the copy is repeated for the rows written meanwhile, the
   new column gets `not null` and the constraints and indexes of the
   old one; the code reads the new column and still writes both.
3. *Stop writing*: the old column becomes optional; the code forgets
   it.
4. *Contract*: the old column is dropped.

A release goes out only when no instance older than the one before it
is running. A removal under a rolling release is the last two.

**The double write is code, in the class that maps the table.** The
entity in `hexagonal` and the model class elsewhere assign both fields
for two releases, and each carries a comment with the release it is
in, which is how a later run of the skill finds where the rename
stands.

**The field that is written but not read is never a primitive.**
Hibernate loads every mapped column, and the rows of the other release
have that one empty.

**One release per run of the skill.** Each run writes one migration
with its code and tests and leaves the build green.

**A migration that moves or rewrites existing values gets a migration
test.** A helper in the test sources (`ScratchSchema`) applies the
project's migrations to a schema of its own up to a chosen version;
the test inserts rows as they were, applies the new migration and
reads them. In the four releases the same test also runs statements
shaped like those of the neighbouring release against the new schema.

## Consequences

- A rename that looked like one line costs four releases and about
  twenty lines of temporary code. The skill asks first whether the
  previous release keeps running, so the one-step rename stays
  available when a short stop is acceptable.
- The migration test proves the migration on the rows the test
  inserts, not on the real data or its volume; the summary keeps
  saying that the size of the tables is for the user to judge.
- The tests of the four releases run SQL shaped like the neighbouring
  release. They do not run two versions of the application side by
  side.
- Each migration test pins its versions, so it keeps passing, and
  keeps costing a schema and a few statements, for as long as the
  migrations exist.
- Renaming a table under a rolling release is not built.

## Alternatives considered

- **Three releases**, as the old outline had: write both and read the
  new column, stop writing the old one, drop it. Reading the new column
  in the first release misses the rows that instances without the
  change write during that rollout, and a release that stops writing
  the old column cannot also drop it.
- **A trigger that keeps the two columns equal.** It would need two
  releases instead of four, but it puts behaviour in the database that
  no class shows, and the project's migrations are tables, constraints
  and indexes only.
- **A view under the old name**, which is what renaming a table under a
  rolling release would need. Not built: the skill renames a table only
  in one step.
