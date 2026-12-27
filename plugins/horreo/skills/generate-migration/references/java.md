# Generating a migration in a Java project

How a schema change is written for PostgreSQL with Flyway, and how the
JPA mapping follows it in each base. Naming and numbering of migration
files are in [java/migrations.md](java/migrations.md); package layouts
in [java/layouts.md](java/layouts.md).

`<base package>` is `project.base-package` from the manifest. The
examples change the `coupon` table of a `Coupon`.

Built, each with `./mvnw -B clean verify` against PostgreSQL:

- On `hexagonal`: a required column with its check, and a column
  renamed in four releases (section 3), once with a partial index and
  a derived query and once with a `check` and a primitive type; a value
  of a closed list renamed, with its `check` and a partial index, and
  another split in two with a longer column; a `unique` replaced by one
  that holds only for some rows, with a statement written by hand that
  relied on it, also one with `on conflict … do update` (without
  `cqrs`); a `check` replaced by another, also to add a value to a closed
  list (with `cqrs` and without it); a `unique nulls not distinct`; and,
  without `cqrs`, an optional column, an index and a `check` of its own
  with its rule in the model.
- On `layered`: a required column with its check, and one without a value
  for existing rows (applied to an empty table, refused with a row in
  it); a `unique` and a
  `check` constraint; an optional column; an index; a `varchar` made
  longer; an optional column made required and back; a column renamed
  in one step and in four releases (a text column, and one with a
  `check` and a primitive type); a column dropped in one step; a code
  put in upper case, with its `check` and a finder; a price moved to a
  smaller unit; and, with `cqrs`, a `unique` replaced by one that holds
  only for some rows, with the statement, the check before saving and the
  finder that relied on it, a `check` replaced by another, and a `unique
  nulls not distinct`.
- On `vertical-slice`: a column of a model in `shared` renamed in one
  step; a table of an entity owned by a feature renamed in one step; a
  column of that entity dropped in one step; and, without `cqrs`, the
  same three constraints as on `layered`.
- Inside a module of a `modular-monolith` without `cqrs`: in a
  vertical-slice one, a `unique` replaced by one that holds only for some
  rows, with the statement and the finder that relied on it, and a
  `unique nulls not distinct`; in a layered one, a `check` replaced by
  another.
- The migration test of section 5 on the three bases; with the
  `ScratchSchema` that takes a `JdbcConnectionDetails`, on `layered` and
  `vertical-slice`.

Not all of it went through a cold run of the skill by a fresh agent:
on `layered` the index, the `check` constraint on its own, the longer
`varchar`, the required column made optional and the rename and the
drop in one step, and on `hexagonal` the partial index and the derived
query in the four releases, ran only in a spike written by hand. On
`hexagonal`, the optional column, the index and the value added to a
closed list did not go through one either; the `check` of its own did. The
changes of stored values (the rename and the split on `hexagonal`,
the format and the unit on `layered`) did go through one, on tables with
rows. So did, on `hexagonal`, the replaced constraints, with the check
before saving and the finder that returns one, the longer column of the
split and `nulls not distinct`. On the other bases and inside a module
the constraints are not known to have gone through one.

**Not built yet:**

- Dropping a table; narrowing a type; a change of type that changes
  the Java type (`integer` to `bigint`).
- Changing the meaning or the format of stored values while the previous
  release still runs; on `layered`, a value of a closed list renamed or
  split.
- A `unique` or a `check` replaced by another while the previous release
  still runs.
- A table renamed while the previous release still runs; a required
  column added while it does; renaming an index that is not a
  constraint (`alter index … rename to …`).
- In the four releases of section 3: moving a `unique` constraint to
  the new column; a removal on its own (releases 3 and 4 ran only as
  the end of a rename); a release 3 without a migration, when the old
  column was already optional; going back one release. On `hexagonal`
  the row of the previous release was loaded through the views port
  only, not through the repository port as the listing of section 5
  shows.
- Renaming a column and keeping the field, with `@Column(name = …)`;
  a `varchar` turned into `text`.
- On `hexagonal`: a rename or a drop in one step, a format or a unit
  changed, a plain `unique` on its own, and the other kinds the table of
  section 1 lists for `layered` only.
- On `vertical-slice`: everything else, including the four releases;
  section 4 says it is done as on `layered`, and that was not run.
- Inside a module of a `modular-monolith`: everything but the three
  constraints above, each only in the module base it names.

**Event sourcing:** not built yet. The event store table and the views
of event-sourced aggregates are changed by hand.

## Before you start

Run the build, make sure it passes, and note how many tests ran and how
many lines of its output contain `WARN` or `ERROR`, to compare at the
end (a later run for the next release of the same change may take the
green build that ended the previous run):

```bash
./mvnw -B clean verify
```

Then list `src/main/resources/db/migration/`, read the migrations that
created and changed the table, and read its mapping. Search `src/` for
the table and column names too: SQL written by hand (a `JdbcClient`
statement, a native `@Query`, an insert in a test) names them and the
compiler will not point at it.

## 1. Kinds of change

| Change | Migrations | Also changes | Built on |
|---|---|---|---|
| Add an optional column | One | Mapping, model if it holds the value, test | `hexagonal`, `layered` |
| Add a version that detects simultaneous changes | One | Mapping, test | `hexagonal`, `layered` |
| Add a required column | One, with a value for existing rows, or without one if the user says the table is empty | Mapping, model, test | `hexagonal`, `layered` |
| Add an index | One | Nothing | `hexagonal`, `layered` |
| Add a `unique` or `check` constraint | One; existing rows must already satisfy it | For a `check`, the model if it does not enforce the rule yet. For a `unique`, nothing here (see below), except over the rows of a list: the model refuses the repeat. A test that breaks the constraint | `layered`; a `check`, also on `hexagonal`; a `unique nulls not distinct`, also on `hexagonal`, `vertical-slice` and in a vertical-slice module |
| Replace a `unique` by one that holds only for some rows | One, if the previous release never runs against the new schema | Statements with `on conflict` and finders that relied on the old one, with their tests; migration test | `hexagonal`, `layered`, `vertical-slice`, a vertical-slice module |
| Replace a `check` by another | One, if the previous release never runs against the new schema; existing rows must satisfy the new one | The model's rule and its test, migration test | `hexagonal`, `layered`, `vertical-slice`, a layered module |
| Make a `varchar` longer | One | The model's rule and its test | `layered` |
| Widen a number (`integer` to `bigint`) | One | Mapping and model: the Java type changes | Not built |
| Make a required column optional | One | Model: it accepts the absence. Test | `layered` |
| Make an optional column required | One, with a value for the rows that have none | Model, test, migration test | `layered` |
| Rename a column | One if the previous release never runs against the new schema; otherwise four releases (section 3) | Mapping, callers, SQL written by hand, migration test | One step: `layered`, `vertical-slice`. Four releases: `hexagonal`, `layered` |
| Rename a table | One if the previous release never runs against the new schema | Mapping, SQL written by hand, migration test | One step: `vertical-slice`. Otherwise not built |
| Drop a column | One if the previous release never runs against the new schema; otherwise two releases (section 3) | Mapping, model, callers and tests, in the same step or an earlier one | One step: `layered`, `vertical-slice` |
| Drop a table | One, after the code stopped using it | Everything that used it | Not built |
| Narrow a type | One; destroys what does not fit | Mapping, model | Not built |
| Change the meaning or the format of stored values | One, with an `update`, if the previous release never runs against the new schema | The constraints and partial indexes that name the values, whatever reads or writes them, migration test | A value of a closed list: `hexagonal`. A format, a unit: `layered`. Otherwise not built |

A new table is not in this list: that of a new aggregate comes from
`generate-aggregate`, and one that belongs to no aggregate and no add-on
is written by hand.

For a kind that is not built, say so before writing: the SQL below, where
there is some, is still the rule, but nobody ran it with the code around
it.

## 2. Writing the migration

The file is `V<n>__<what_it_does>.sql` with the next number, as
[java/migrations.md](java/migrations.md) says. One file per change. Plain
PostgreSQL, lowercase.

**Add an optional column:**

```sql
alter table coupon add column note text;
```

When nothing provides the value yet, the model gets it through a method
of its own (`describe(…)`), not through the constructor, so no caller
changes; a blank text is stored as `null`.

**Add a required column.** In one statement with a default, which
PostgreSQL applies to existing rows without rewriting the table; then
drop the default if new rows must always provide the value:

```sql
alter table coupon add column max_uses integer not null default 1
    constraint coupon_max_uses_check check (max_uses > 0);
alter table coupon alter column max_uses drop default;
```

When the previous release still runs during the rollout, keep the
default in this migration, because that release inserts without the
column, and drop it in the next release (written, not run).

When the user says that no value is right for existing rows and that the
table is empty, leave the default out:

```sql
alter table coupon add column max_uses integer not null
    constraint coupon_max_uses_check check (max_uses > 0);
```

If there are rows after all, PostgreSQL refuses it ("column "max_uses" of
relation "coupon" contains null values"), the application does not start
and the table stays as it was; the user then decides the value. Say so in
the summary. It is not for a rollout in which the previous release still
runs: its inserts do not fill the column.

The new value then has to come from somewhere in the code. Ask the user
which callers provide it; a caller that has no value yet gets the one
the user names, and the summary lists those callers.

**Detect simultaneous changes** of an aggregate that exists. If the class
mapped with JPA already has a `@Version` field, as `generate-aggregate`
writes it unless the user asks otherwise, say so and stop. Without it, two
requests that change it at the same moment both succeed, and one change
is lost. A version refuses the second:

```sql
alter table coupon add column version bigint not null default 0;
```

Keep the default: a statement that inserts a row without naming the
version needs it. The class mapped with JPA gets the field, without
getter or setter:

```java
@Version
private Long version;
```

The commit then raises Spring's `OptimisticLockingFailureException`.
Where the model class is the entity, `save` of a new object whose id
exists then fails on the primary key instead of overwriting the stored
one: look for code that relies on that, and tell the user.
With `rest-api`, name `generate-endpoint`, which answers it with `409` in
every operation that changes the aggregate. While instances of the
previous release still run, their changes do not raise the version, so
the check works fully only when they are gone.

Test it in the integration test of the storage, in a method with
`@Transactional(propagation = Propagation.NOT_SUPPORTED)`. Store a row
with a `TransactionTemplate`. In a second transaction load it, let
another thread load, change, save and commit it, then change and save the
first one, all before that second transaction ends. Expect
`OptimisticLockingFailureException` from it, and delete the row in a
`finally`, because this test commits.

When the value for existing rows is computed, add the column as
nullable, fill it, then make it required:

```sql
alter table coupon add column code_upper text;
update coupon set code_upper = upper(code);
alter table coupon alter column code_upper set not null;
```

**Make an optional column required.** Existing rows without a value get
the one the user names, in the same file, before the constraint:

```sql
update coupon set note = 'No note' where note is null;
alter table coupon alter column note set not null;
```

The model then refuses the absence and takes the value where it is
created (constructor or factory). The value the user names for callers
that have none is passed at the edge: the controller, endpoint or
inbound adapter, not the model or the service. This migration changes
existing rows: write the migration test of section 5. A `not null`
needs no test that breaks it.

**Make a required column optional:**

```sql
alter table coupon alter column note drop not null;
```

The model accepts the absence (in the examples a blank text is stored
as `null`), with a unit test and a mapping test that stores and loads
one without the value.

**Make a `varchar` longer:**

```sql
alter table coupon alter column code type varchar(64);
```

PostgreSQL does not rewrite the table for a longer `varchar` or for
`text`. Change the length in the model's rule and its message, test the
new limit in the model's unit test, and store and load a value of the
new length in the mapping test. `integer` to `bigint` does rewrite the
table and changes the Java type from `int` to `long` wherever the value
travels (not built).

**Index.** Named `<table>_<columns>_idx`; a partial index when the
queries only look at some rows:

```sql
create index coupon_expires_at_idx on coupon (expires_at) where redeemed_at is null;
```

**Constraints.** Named, so that a later migration and an error message
can refer to them:

```sql
alter table coupon add constraint coupon_code_key unique (code);
alter table coupon add constraint coupon_percent_off_check check (percent_off between 1 and 100);
```

A `unique` constraint is the database's last word, not the user's
answer: once it exists, saving a duplicate fails with a
`DataIntegrityViolationException` that nothing maps. The use case that
creates or renames refuses a duplicate with an exception of its own,
which `generate-endpoint` maps: by a check, and by translating the
violation when two requests pass the check at the same time.
`generate-use-case` writes both, also in a use case that exists. Say in
the summary which of the two is missing and name that skill. If values
that differ only in case or surrounding spaces count as the same, the
model must normalise them or the index must be on the normalised
expression.

Any `unique` over the table of a list mapped with `@OrderColumn`, of one
column (`sku`) or several (`order_id, sku`), ends in `deferrable
initially deferred`: Hibernate updates those rows one by one, and moving
or removing an element leaves a value twice for a moment. Only there: it
is checked at the commit, where no `catch` of a use case sees it. So the
model refuses a value repeated in its list, and the use case checks one
that another root may hold.

If existing rows may break the new constraint, the migration fails and
nothing is applied. For a `unique`, this query lists them. If case or
surrounding spaces do not count, write what the constraint compares, such
as `lower(trim(code))`, wherever `code` appears:

```sql
select code, count(*) from coupon group by code having count(code) > 1;
```

What the user decides about those rows goes in an `update` or `delete`
before the constraint, in the same file.

A `unique` accepts the same row twice when one of its columns is null,
because two nulls count as different: with `unique (code, region)`,
`'WELCOME'` without a region enters any number of times. If one of the
columns is optional, say so when showing the SQL. When two rows without
the value are the same thing, write:

```sql
alter table coupon add constraint coupon_code_region_key unique nulls not distinct (code, region);
```

The query that lists the duplicates then counts rows, `having count(*) >
1`, because `count(region)` leaves out the nulls. The test that breaks the
constraint inserts two rows without the value.

**Replace a `unique` by one that holds only for some rows** (a code that
can be used again once its coupon is redeemed). Only when the previous
release never runs against the new schema: a statement of its own with
`on conflict (code)` fails there every time, and a finder that returns one
fails once a code is used again. If it still runs, this is not built: say
so and stop, unless the user can stop the service for the release.

A `unique` constraint takes no condition; a unique index does:

```sql
alter table coupon drop constraint coupon_code_key;
create unique index coupon_code_key on coupon (code) where redeemed_at is null;
```

The index keeps the name of the constraint (`<table>_<column>_key` if it
was written without one), so code that compares it to
translate the violation (`getConstraintName()`) stays right. It is an
index from then on: a later migration changes it with `drop index` or
`alter index … rename to …`. The condition reads columns of the row only;
PostgreSQL refuses `now()` in it, so "not expired yet" cannot be one.
Existing rows cannot break the new rule. Do not use it over the table of
a list mapped with `@OrderColumn`: an index cannot be deferred. The file
is `V<n>__free_code_of_redeemed_coupon.sql`.

The code that relied on the old rule still compiles. Look for it:

```bash
grep -rniE -B 12 "on conflict" src/
```

- **A statement that inserts into this table with
  `on conflict (code)`** no longer finds its index and fails every time
  it runs, also when nothing is repeated: "there is no unique or
  exclusion constraint matching the ON CONFLICT specification". It must
  repeat the condition of the index, with its values written out:

  ```sql
  insert into coupon (id, code, percent_off, expires_at)
  values (:id, :code, :percentOff, :expiresAt)
  on conflict (code) where redeemed_at is null do nothing
  ```

  `on conflict on constraint coupon_code_key` fails too, because an index
  is not a constraint: write the columns and the condition instead. One
  over other columns (`on conflict (id)`) stays. Only a test that runs
  the statement notices: if there is none, write it in the mapping test,
  with a repeat that stores nothing and one that is stored because the
  first row is outside the condition.

  The in-memory fake of `saveIfAbsent` follows the same condition, and
  no test above notices when it does not. One that keeps its objects by
  that value (`putIfAbsent`) keeps them by id from now on, and before
  storing looks for one with the value that is inside the condition. The
  test of the use case gets one more method: put an object outside the
  condition in the fake, call the use case with the same value, and check
  that the new one was stored: by its id if the command carries it
  (another id, then), otherwise through the fake's own accessor, which now
  holds two (`registersACouponWithTheCodeOfARedeemedOne`).
- **The check before saving** (`existsByCode`) refuses what the database
  now accepts. Give it the same condition
  (`existsByCodeAndRedeemedAtIsNull`), in the in-memory fake as well, and
  extend its tests with a row outside the condition.
- **A finder that returns one** (`Optional<Coupon> findByCode`) can now
  find several rows and fails then (`IncorrectResultSizeDataAccessException`).
  Name each one in the summary with what calls it, and give it the same
  condition only if its callers want the row the rule still covers.

**Replace a `check` by another**, here a percentage from 1 to 100
that goes from 5 to 100 from now on:

```sql
alter table coupon drop constraint coupon_percent_off_check;
update coupon set percent_off = 5 where percent_off < 5;
alter table coupon add constraint coupon_percent_off_check check (percent_off between 5 and 100);
```

Only when the previous release never runs against the new schema: what it
writes may be refused. If it still runs, say so and stop, as above.

The `update` is what the user decides about the rows that break the new
rule; leave it out if every value the old one accepted satisfies the new
one. This query lists them, and with any left the migration fails and
nothing is applied:

```sql
select * from coupon where not (percent_off between 5 and 100);
```

The rule of the model and its message change in the same step, with its
unit test at the new limits. The request schemas of the contract may still
carry the old limits (`minimum`, `maximum`): the summary names them. The
file is `V<n>__change_limits_of_percent_off_of_coupon.sql`. When the new
rule adds a value to a closed list, follow also *A new value of a closed
list* in section 4.

**Rename a column, in one step.** Only when the previous release never
runs against the new schema (it is stopped before the new one starts);
otherwise section 3.

```sql
alter table coupon rename column code to voucher_code;
alter table coupon rename constraint coupon_code_key to coupon_voucher_code_key;
alter index coupon_code_idx rename to coupon_voucher_code_idx;
```

Constraints and indexes follow the column but keep their names. Rename
each one whose name carries the old column name, so that names keep
telling the truth; leave out the lines for those the column does not
have. A constraint written without a name in an earlier migration has
the name PostgreSQL gave it: `<table>_<column>_check`,
`<table>_<column>_key`, `<table>_pkey`. A `check` that compares several
columns is `<table>_check`, also when it is written next to one of them.
When a name is taken, a number follows it, in the order they were
created: `<table>_check1`, `<table>_check2`, `<table>_<column>_check1`.
When unsure, read the name in a database that has the migrations:
`select conname, pg_get_constraintdef(oid) from pg_constraint where
conrelid = 'coupon'::regclass`. PostgreSQL 18 also names every
`not null` (`<table>_<column>_not_null`) and keeps that name through a
rename; leave those alone, here and when a table is renamed: nothing
refers to them by name. The code may refer to a `unique` constraint or a
primary key, to translate its violation (`getConstraintName()`): search
`src/main/java` for each old name and change it in the same step. Then change the code as section 4 says and
write the migration test of section 5. The file is
`V<n>__rename_code_of_coupon_to_voucher_code.sql`.

**Rename a table, in one step.** Under the same condition:

```sql
alter table coupon rename to voucher;
alter table voucher rename constraint coupon_pkey to voucher_pkey;
```

Rows, constraints, indexes and foreign keys that point at the table
follow it; rename the constraints and indexes whose names carry the old
table name (`alter index … rename to …` for an index that is not a
constraint). In the code only `@Table(name = …)`, SQL written by hand
and the constraint names it compares change: the class keeps its name
unless the user asks to rename the concept too, which is a refactoring
of its own. Write the migration
test of section 5 (`RenameCouponTableMigrationTest`): a row inserted
into the old table is read from the new one. The file is
`V<n>__rename_coupon_to_voucher.sql`.

**Drop a column, in one step.** Under the same condition, and after the
explicit yes the skill asks for:

```sql
alter table coupon drop column note;
```

PostgreSQL drops the constraints and indexes on that column with it.
The same step removes the field from the mapping and from the model
(its parameter in constructors and factories, its accessor, its rule),
fixes the callers, and removes the tests and the test data that were
about it; a test that was about more keeps the rest. Search `src/` for
the column name afterwards: earlier migrations and earlier migration
tests still name it and stay as they are. A drop in one step gets no
migration test. The file is `V<n>__drop_note_from_coupon.sql`.

**Change stored values, in one step.** Only when the previous release
never runs against the new schema: it cannot read the new values, and
what it writes is refused, or stored in the old form. If it still runs,
this is not built: say so and stop, unless the user can stop the service
for the release.

A value of a closed list **renamed**, here with a `status` that is an
enum in the model:

```sql
alter table coupon drop constraint coupon_status_check;
drop index coupon_new_idx;
update coupon set status = 'ISSUED' where status = 'NEW';
alter table coupon add constraint coupon_status_check check (status in ('ISSUED', 'REDEEMED'));
create index coupon_issued_idx on coupon (expires_at) where status = 'ISSUED';
```

The `check` goes first, because it refuses the `update`, and comes back
last, when every row satisfies it. Search the migrations for the old
value: every `check` that names it is replaced, also one that compares
several columns, and so is a partial index or a column default. Of
these only a `check` stops the migration. A partial index left behind is
accepted and covers no row from then on; a default left behind makes the
next insert that relies on it fail. If the new value is longer than the
column, make the column longer (`alter column status type varchar(32)`)
before the `update`.

A value **split** in several gets one `update` per new value, with the
condition the user names, over columns the table has, between the same
two lines for the `check`:

```sql
alter table coupon drop constraint coupon_status_check;
update coupon set status = 'RESERVED' where status = 'ISSUED' and customer_id is not null;
alter table coupon add constraint coupon_status_check check (status in ('ISSUED', 'RESERVED', 'REDEEMED'));
```

A partial index that names a value that stays is left alone if its
queries still look for that value only. If nothing stored tells the rows
apart, ask which of the values all of them get. The files are
`V<n>__rename_status_new_of_coupon_to_issued.sql` and
`V<n>__split_status_issued_of_coupon.sql`.

A **format**, here a code that was stored in lower case and is stored in
upper case from now on:

```sql
alter table coupon drop constraint coupon_code_check;
update coupon set code = upper(code) where code <> upper(code);
alter table coupon add constraint coupon_code_check check (code ~ '^[A-Z0-9-]+$');
```

Leave out the first line if no `check` contradicts the new format. The
last one is written also when the column had no `check`: the model
enforces the format from now on, so the database declares it. If
the column is `unique`, two values that become the same make the
migration fail: give the user the query of *Constraints* above, with
`upper(code)` wherever `code` appears, and follow it. `upper` and Java's
`toUpperCase(Locale.ROOT)` agree on the letters A to Z, not on every
letter (`ß`): when the values may have others, tell the user. In the
same way `trim` removes spaces only, and `strip()` other white space
(tabs, line breaks) too. The file is `V<n>__store_code_of_coupon_in_upper_case.sql`.

A **unit**:

```sql
alter table coupon rename column discount_cents to discount_mills;
alter table coupon rename constraint coupon_discount_cents_check to coupon_discount_mills_check;
update coupon set discount_mills = discount_mills * 10;
```

A column whose name says the unit is renamed in the same file, as in a
rename in one step, so that no code reads the new unit under the old
name. A `check` with a limit in the old unit is dropped before the
`update` and added after it with the limit converted. A value that no
longer fits the type makes the migration fail and nothing is applied.
The file is `V<n>__store_discount_of_coupon_in_mills.sql`.

An `update` that cannot be undone from its result (upper case, a rounded
number, two values merged in one) destroys the former values: it needs the explicit yes the skill
asks for. The code changes as section 4 says; the migration test and the
test of the replaced `check` are in section 5.

Rules:

- Flyway runs each migration in a transaction on PostgreSQL: it applies
  completely or not at all. `create index concurrently` cannot run in a
  transaction; do not use it here, and tell the user if the table is
  large enough for a plain `create index` to matter. The same goes for
  an `update` of every row and for `set not null`, which reads the
  whole table while holding a lock.
- No statements that depend on the data of one environment (ids,
  customer names).
- Types and checks follow the same table as the rest of the project:
  `uuid`, `text`, `integer`, `bigint`, `boolean`,
  `timestamp with time zone`, `date`, `numeric(p, s)`; enums as
  `varchar(32)` with a `check (… in (…))`. A format the user wants
  the database to hold too is a regular expression check:
  `check (currency ~ '^[A-Z]{3}$')`. Adding a value to an enum
  means replacing that check: drop the constraint by name and add it
  again with the new list. The build then passes, but reading a row with
  the new value through the API can be a `500`: follow *A new value of a
  closed list* in section 4.
- A column that holds the id of another aggregate has no foreign key,
  unless the user wants one to an aggregate of the same service or module
  that is never removed; the parts of an aggregate have one to their
  root.

## 3. Renames and removals while the previous release still runs

In a rolling release the first new instance applies the migration while
instances of the previous release keep serving. Two things follow, and
every step below is built on them:

- a migration must leave the SQL of the previous release working;
- the code must cope with the rows the previous release writes while
  both run.

So a column is renamed in **four releases**, each with its own
migration, its own run of this skill and its own green build. Do one
per run, say which one it was and what the next one is, and tell the
user the condition for releasing it: **a release goes out only when no
instance older than the one before it is running**.

| Release | Migration | The code |
|---|---|---|
| 1. Expand | Adds the new column, optional, and copies the old one into it | Writes both columns, still reads the old one |
| 2. Switch | Copies again, makes the new column required, gives it the constraints and indexes of the old one | Reads the new column, still writes both |
| 3. Stop writing | Makes the old column optional | No longer knows the old column |
| 4. Contract | Drops the old column | Nothing changes |

Why not fewer: reading the new column in release 1 would miss the rows
that instances without the change write during that rollout, which
leave it empty; stopping the writes in release 2 would hide new rows
from release 1, which still reads the old column; and dropping the
column in release 3 would break the inserts of release 2, which still
names it.

To find out where a rename stands, read the mapping and the latest
migrations:

| The project has | Next |
|---|---|
| Only the old column | Release 1 |
| Both columns; the getter returns the old field, and the new field carries the comment "release 1 of 4" | Release 2 |
| Both columns; the getter returns the new field, and the old field carries the comment "release 2 of 4" | Release 3 |
| Both columns; the mapping has only the new field | Release 4 |
| Only the new column | Nothing: the rename is finished |

The examples rename `coupon.code` to `voucher_code`. The code of each
release is in section 4 for the base, and the tests in section 5.

**Release 1, expand** (`V<n>__add_voucher_code_to_coupon.sql`):

```sql
alter table coupon add column voucher_code text;
update coupon set voucher_code = code;
```

The new column has the type of the old one (`text` here, because
`code` is `text`; a `varchar(120)` stays a `varchar(120)`) and no
`not null`, no default and no constraint yet: the previous release
inserts without it.

**Release 2, switch** (`V<n>__require_voucher_code_of_coupon.sql`):

```sql
update coupon set voucher_code = code where voucher_code is distinct from code;
alter table coupon alter column voucher_code set not null;
alter table coupon add constraint coupon_voucher_code_check check (voucher_code = upper(voucher_code));
create index coupon_voucher_code_idx on coupon (voucher_code);
```

The `update` repairs the rows that instances without the change wrote or
changed after release 1: they set only the old column. Then come, each
only if the old column has it: `set not null`, each `check` and `unique`
constraint, and each index, with names for the new column. Read them
from the migrations; leave out the lines that do not apply. A check
that was written without a name is found as section 2 says. The ones on
the old column stay until it is dropped. A `check` or `unique` created
here is a new constraint for section 5: it gets its test that breaks
it, whose insert gives the old column a valid value and the new one
the broken value, so that the new constraint is the one that refuses;
from release 3 that insert names only the new column. A use case that
compares the name of a `unique` accepts both names from this release,
which writes both columns, and only the new one from release 3.

**Release 3, stop writing** (`V<n>__stop_requiring_code_of_coupon.sql`):

```sql
alter table coupon alter column code drop not null;
```

Without this, the first insert of the new code, which no longer names
the old column, fails. If the old column was already optional there is
no migration in this release, only the code change; it is still a
release of its own.

**Release 4, contract** (`V<n>__drop_code_from_coupon.sql`):

```sql
alter table coupon drop column code;
```

The constraints and indexes of the old column go with it. This is a
drop: say that the old column is destroyed and that its values live on
in the new one, and wait for the explicit yes like for any other drop.

Until release 4, going back one release is safe: the schema of each
release still serves the code of the one before.

**A removal** while the previous release still runs is releases 3 and 4
on their own: first the code stops using the column, and the column
becomes optional if it was required; a later release drops it. The
explicit yes is asked before the first of the two, because from then on
new rows no longer have the value.

**A table** renamed while the previous release still runs is not built.

## 4. The mapping and the model

The build validates the mapping against the schema
(`spring.jpa.hibernate.ddl-auto: validate`), so a column the entity
expects and the database lacks stops the application. A column the
database has and the entity ignores is accepted, but a required one
without a default then breaks every insert.

Spring Boot maps a field `maxUses` to the column `max_uses` on its own;
add `@Column(name = …)` only when the names differ or the project's
other entities write it out.

**What a renamed column renames in the code.** The field mapped to it
takes the new name, with its getter and setter, and so do repository
methods derived from the field name (`findByCode` becomes
`findByVoucherCode`) and JPQL that names it. What calls them is fixed
until the build compiles. Nothing else is renamed: methods that say
what happens (`rename`, `redeem`), parameters, messages, comments and
test names, the aggregate in `hexagonal`, the request and response
types and the contract keep their names, and the summary says so. This
is the default, also when the user only says that the API keeps its
name. If the user wants the code left alone, keep the field
and put `@Column(name = "voucher_code")` on it instead.

SQL written by hand does not stop compiling. Search `src/` for the old
column or table name and change every statement, in the tests too.

**What a changed value changes in the code.** With
`@Enumerated(EnumType.STRING)` the stored value is the name of the
constant, so the constant is renamed, or the new ones are added and the
model decides which one applies. After a split, a query or a rule that
names the old constant still compiles and now covers fewer rows: name
each one in the summary. Methods keep their names
(`findNewCreatedUpTo`), as in a rename. Text does not stop compiling:
search `src/` for the old value, in SQL, JPQL and tests.

The contract, the views and the events keep the value they had. Look for
the places where the constant becomes text (`name()`): an unknown value
then fails only when it runs, in the type generated from the contract.
Translate it there, with a `switch` over the enum and no `default`, so
that the compiler asks about the next constant. In `hexagonal` with
`cqrs` that place is the views adapter:

```java
// the contract keeps the name NEW
private static String statusOf(CouponEntity entity) {
    return switch (entity.getStatus()) {
        case ISSUED, RESERVED -> "NEW";
        case REDEEMED -> "REDEEMED";
    };
}
```

Look for the other direction too: where a request or a filter becomes
the constant (`valueOf(…)`), the value the contract keeps also compiles
and fails only when it runs, with an error that nobody handles. The
`of(…)` that `generate-endpoint` writes in the enum hides it: the client
gets a `400` for a value the contract accepts. Translate it there as
well. After a split, a kept value in a filter means several constants:
translate it to all of them, and the query compares with `in`, not `=`. In
a body it can become only one. If nothing stored told the rows apart,
that is the value all of them got, and the summary says so. After a split
with a condition, turn it into one of the new constants without asking,
and name in the summary the constant it becomes.

Showing the new value to the callers of the API is a change of the
contract: name it in the summary, do not do it. Events already published
or waiting in the outbox are not changed.

**A new value of a closed list** is not in the contract either, and the
build does not notice: where `name()` turns it into text, the type
generated from `openapi.yaml` refuses it when it runs ("Unexpected
value"). Reading a row with that value answers `500`, and so does a list
that holds one such row. Look for the same places. There are two ways
out:

- **Translate it** with the `switch` above, only if the user has said
  which value of the contract stands for the new one. In `hexagonal`
  without `cqrs` its place is the controller, where the aggregate becomes
  the response.
- **Add it to the `enum` of `openapi.yaml`.** It changes a published
  contract, so it is not done here. The summary names each schema that
  lacks it and, if the value was not translated, says that those reads
  answer `500` until one of the two is done. Say it already when showing
  the SQL, before writing.

Both were run on `hexagonal`, with `cqrs` and without it. An event has no
such type: a payload that carries the enum is published with the new
value, although `asyncapi.yaml` does not list it, and the build passes
(run once, on `hexagonal` with `cqrs` and Kafka, with an enum that is not
stored). The summary names that document too.

For a format, the model puts the value in the new form where it is
assigned, and whatever looks it up passes its argument through the same
method: a finder that receives the old form finds nothing and does not
fail. So one test stores a value and looks it up in the old form, through
what converts the argument (the service or the API): a test of the
repository alone does not notice. The API answers with the new form; say
so in the summary.

For a unit, the model and the mapping hold the new one, and the edge that
speaks the contract (controller, endpoint, inbound adapter) converts in
both directions. Multiplying makes the greatest accepted value smaller:
refuse what no longer fits as any other invalid value
(`cents > Long.MAX_VALUE / 10`), before it overflows. If the new unit can
hold values the contract cannot express, tell the user: the division
loses them.

### Base `hexagonal`

The mapping is the JPA entity in `<outbound adapters>.persistence`;
the domain does not know the database.

For a new value the aggregate holds, change in this order, each with its
test:

1. **The aggregate**, in the domain: the field, how it gets its value
   (a parameter of the factory, or an operation), its rule, and the
   `restore` factory. A value with a rule of its own is a value object,
   as the domain's other values are: a record that validates in its
   compact constructor.
2. **The entity**: the field with its getter and setter.
3. **The adapter**: copy the value in `save` and pass it to `restore`.
4. **The persistence adapter test**: it already compares a restored
   aggregate with the saved one; make sure the test data sets the new
   value to something other than what existing rows got, so that a
   mapping that drops it fails.

Callers of the factory or of `restore` stop compiling; fix them
(use cases, tests, fakes). A new parameter of the factory travels from
the caller: add it to the use case's command, and let each inbound
adapter that has no value yet pass the one the user named. Events and
contracts that carry related data (an amount whose currency is now
known) are not changed here: list them in the summary, with the skill
that adds the field to each (`generate-domain-event` to an event,
`generate-endpoint` to the answer of an operation). With the `cqrs`
add-on, a view that should show the new value changes in its record and
in the views adapter; do that only if the user asked for it. If they
did not, the view still lacks the value: `generate-endpoint` refuses to
add the field to the answer, and no skill adds it to the view. The summary
gives both steps in this order: first the view record and its adapter, by
hand, then `generate-endpoint`.

An index, or a constraint the domain already enforces, changes no Java
code.

**A rename** stays inside the persistence package: the entity, the
adapters that call its accessors (the views adapter too, with `cqrs`)
and the Spring Data repository. The aggregate and its tests do not
change.

**A rename in four releases** (section 3). The entity is the one place
that knows both columns, so the double write lives in its setter and
the adapters never see it.

Release 1: the entity gains the new field, and the setter of the old
one fills both. No code reads the new field yet, so it has no getter.

```java
@Column(name = "code")
private String code;

// Rename of code to voucher_code, release 1 of 4: written together with code, not read yet.
@Column(name = "voucher_code")
private String voucherCode;

void setCode(String code) {
    this.code = code;
    this.voucherCode = code;
}
```

**The field that is written but not read is never a primitive.**
Hibernate still loads its column, and the rows the other release writes
have it empty: a `null` loaded into `long`, `int` or `boolean` fails
with "Null value was assigned to a property of primitive type". When
the column maps to a primitive, declare that one field with the wrapper
type (`private Long voucherCents;`) for as long as it carries the
comment: the new field in release 1, the old field in release 2. The
field that is read keeps the primitive.

Release 2: the accessors take the new name and read the new field; the
setter still fills both. The adapters call the renamed accessors, and a
derived query on the field is renamed in the Spring Data repository and
where the adapter calls it.

```java
// Rename of code to voucher_code, release 2 of 4: still written, no longer read.
@Column(name = "code")
private String code;

@Column(name = "voucher_code")
private String voucherCode;

String getVoucherCode() {
    return voucherCode;
}

void setVoucherCode(String voucherCode) {
    this.voucherCode = voucherCode;
    this.code = voucherCode;
}
```

With a primitive the two fields swap types here: the new one, now
required and read, becomes `long`; the old one becomes `Long`, because
release 3 will leave it empty while this release still runs.

Release 3: the old field, its comment and its line in the setter go.
Release 4 changes no code outside the tests.

### Base `layered`

The model class in `model` is the entity: add the field, how it gets its
value, its rule and its getter there, and extend the model's unit test
and the repository test in `repository`. Request and response types in
`dto` are generated from the contract and are not changed here.

**A rename** changes the field and its getter in the model class; the
callers of the getter (the controller that fills the response, a
service, the tests) are fixed.

**A rename in four releases** (section 3). The model class knows both
columns; every place that assigns the old field assigns both.

Release 1: the new field, without a getter. The rule about primitives
in the `hexagonal` section applies here too: the field that is written
but not read has the wrapper type (`Long`, `Integer`, `Boolean`) when
the other one is a primitive, and the two swap in release 2.

```java
private String code;

// Rename of code to voucher_code, release 1 of 4: written together with code, not read yet.
private String voucherCode;

public void changeCode(String newCode) {
    // the rule, unchanged
    this.code = newCode.strip();
    this.voucherCode = this.code;
}
```

Release 2: the getter takes the new name and returns the new field; its
callers are fixed; both are still assigned.

```java
// Rename of code to voucher_code, release 2 of 4: still written, no longer read.
private String code;

private String voucherCode;

public void changeCode(String newCode) {
    // the rule, unchanged
    this.voucherCode = newCode.strip();
    this.code = this.voucherCode;
}

public String getVoucherCode() {
    return voucherCode;
}
```

Release 3: the old field, its comment and its assignments go. Release 4
changes no code outside the tests.

### Base `vertical-slice`

As `layered`; the entity is in `shared.<concept>` or in the feature that
owns it, with its tests in the matching test package. A getter of an
entity in `shared` is called from several features: fix each handler
that calls it. The records a feature returns and the generated response
types keep their component names.

### Base `modular-monolith`

Built only for the constraints that the list at the top names. The table
belongs to one module and its name starts with the module name. Follow
the section of that module's base inside the module package. All modules
share one migration history: the next number is the next for the whole
project, and the file name says which module's table changes
(`V7__add_max_uses_to_orders_coupon.sql`). A migration never touches
tables of two modules.

## 5. Tests

**The mapping.** The test that stores and loads through the changed
mapping (the persistence adapter test in `hexagonal`, the
`@DataJpaTest` of the repository elsewhere) covers the change: extend
it as section 4 says. If the table has no such test, write one as
`add-persistence` would, in the matching test package:

```java
@DataJpaTest
@Import(DatabaseConfiguration.class)
class CouponRepositoryTest {
```

with `DataJpaTest` from
`org.springframework.boot.data.jpa.test.autoconfigure` and, in
`hexagonal`, the adapter added to `@Import`. `DatabaseConfiguration` is in
the base package of the test sources; if the project does not have it,
this test and the one of the migration (below) import
`TestcontainersConfiguration`, from the same package, like its other
tests.

Inside a `@DataJpaTest`, `findById` right after a save returns the
instance just saved. To prove that a value was stored, inject
`TestEntityManager` (`org.springframework.boot.jpa.test.autoconfigure`)
and call `flush()` and `clear()` before loading, or read the column
with `JdbcClient` after `flush()`.

**A new constraint**, including the `check` of a new column, gets a test
that breaks it at the database, going around the model, in the same
test class. Use values no other test of the class uses:

```java
@Autowired
JdbcClient jdbc;

@Test
void theDatabaseRefusesTwoCouponsWithTheSameCode() {
    insertCoupon("WELCOME");

    assertThatThrownBy(() -> insertCoupon("WELCOME")).isInstanceOf(DuplicateKeyException.class);
}

private void insertCoupon(String code) {
    jdbc.sql("""
            insert into coupon (id, code, percent_off, expires_at)
            values (:id, :code, 10, now() + interval '7 days')
            """).param("id", UUID.randomUUID()).param("code", code).update();
}
```

`JdbcClient` is `org.springframework.jdbc.core.simple.JdbcClient`. A
broken `unique` raises `org.springframework.dao.DuplicateKeyException`;
a broken `check` or `not null` raises
`org.springframework.dao.DataIntegrityViolationException`. The insert
lists every required column of the table. The broken statement is the
last one of its test: PostgreSQL aborts the transaction after it.

A `check` replaced because the stored values changed counts as new: the
test inserts the old value, or one in the old format, and expects the
refusal. A constraint that was only renamed does not.

A `unique` or a `check` **replaced by another rule** is tested in the
migration test below instead, which shows what it refuses and what it no
longer refuses. If a test of the class that maps the table broke the old
one, change its values to break the new one.

A `deferrable initially deferred` constraint does not refuse the second
insert, and this test never commits. Do not remove the words to make it
pass: insert both rows, with helpers like `insertCoupon`, and ask for the
check:

```java
@Test
void theDatabaseRefusesTheSameProductTwiceInAnOrder() {
    var orderId = insertOrder();
    insertLine(orderId, 0, "MUG-1");
    insertLine(orderId, 1, "MUG-1");

    assertThatThrownBy(() -> jdbc.sql("set constraints all immediate").update())
            .isInstanceOf(DuplicateKeyException.class);
}
```

A second test saves an aggregate with two parts, saves it again with the
two swapped, and reads it back, with `entityManager.flush()` after each
save and `clear()` before the read: without `flush()` nothing is written
and it proves nothing.

**Existing rows: the migration test.** The build applies every
migration to an empty database before any test runs, so what a
migration does to rows that are already there is not exercised by it.
For a migration that moves or rewrites existing values (a rename, each
release of section 3, an `update` that fills, fixes or converts rows) write a test
that applies the migrations up to the one before, inserts rows as they
were, applies the new one and reads them. Do not add test data to a
migration instead.

The test needs a helper, written once in the root test package (next to
`DatabaseConfiguration` or, in a project without it,
`TestcontainersConfiguration`) if the project does not have it. If the
project has one that takes a `PostgreSQLContainer`, leave it as it is,
and the new test injects the container as the tests next to it do.

```java
package <base package>;

import java.util.concurrent.atomic.AtomicInteger;
import org.flywaydb.core.Flyway;
import org.postgresql.ds.PGSimpleDataSource;
import org.springframework.boot.jdbc.autoconfigure.JdbcConnectionDetails;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * A schema of its own in the test database, migrated up to a chosen version. A test puts rows in it as they
 * were before a migration, applies the migration and looks at what became of them.
 */
public final class ScratchSchema implements AutoCloseable {

    private static final AtomicInteger COUNTER = new AtomicInteger();

    private final String name = "scratch_" + COUNTER.incrementAndGet();

    private final PGSimpleDataSource dataSource = new PGSimpleDataSource();

    public ScratchSchema(JdbcConnectionDetails postgres) {
        dataSource.setUrl(postgres.getJdbcUrl());
        dataSource.setUser(postgres.getUsername());
        dataSource.setPassword(postgres.getPassword());
        dataSource.setCurrentSchema(name);
    }

    public ScratchSchema migrateTo(int version) {
        Flyway.configure().dataSource(dataSource).schemas(name).target(String.valueOf(version)).load().migrate();
        return this;
    }

    public JdbcClient jdbc() {
        return JdbcClient.create(dataSource);
    }

    @Override
    public void close() {
        jdbc().sql("drop schema if exists " + name + " cascade").update();
    }
}
```

It needs no new dependency: Flyway and the PostgreSQL driver are
already on the test classpath. Its statements run outside the test's
transaction, in a schema nothing else uses.

The test is one class per change, in the root test package, named after
the change (`RenameCouponCodeMigrationTest`,
`RequireCouponNoteMigrationTest`), with one method per migration. The
versions are written as numbers and never change later: the test keeps
passing after newer migrations exist, because it stops at its own. For
a one-step rename, where `V4` is the new migration:

```java
package <base package>;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.autoconfigure.JdbcConnectionDetails;
import org.springframework.context.annotation.Import;

@DataJpaTest
@Import(DatabaseConfiguration.class)
class RenameCouponCodeMigrationTest {

    @Autowired
    JdbcConnectionDetails postgres;

    @Test
    void existingCouponsKeepTheirCodeUnderTheNewName() {
        try (var schema = new ScratchSchema(postgres).migrateTo(3)) {
            var id = UUID.randomUUID();
            schema.jdbc().sql("""
                    insert into coupon (id, code, percent_off, expires_at)
                    values (:id, 'WELCOME', 10, now() + interval '7 days')
                    """).param("id", id).update();

            schema.migrateTo(4);

            assertThat(schema.jdbc().sql("select voucher_code from coupon where id = :id").param("id", id)
                    .query(String.class).single()).isEqualTo("WELCOME");
        }
    }
}
```

The inserts are SQL as the schema was at that version, not the model,
which only knows the newest one. Compare a value that is awkward to
pass as a parameter inside the query instead
(`select count(*) from … where ordered_at = placed_at`, read as
`Long.class`).

**When the values change** (`RenameNewCouponStatusMigrationTest`,
`UpperCaseCouponCodeMigrationTest`) the test inserts more than one row:
for a closed list, one with each value it had, the ones that stay too;
for a split, rows on both sides of its condition, at the limit if it is a
number; for a format, one in the old form, one the change leaves as it
is and, if the column is optional, one without a value. For a rename:

```java
@Test
void newCouponsAreIssuedAndTheOthersKeepTheirStatus() {
    try (var schema = new ScratchSchema(postgres).migrateTo(3)) {
        var fresh = insertCoupon(schema.jdbc(), "NEW");
        var redeemed = insertCoupon(schema.jdbc(), "REDEEMED");

        schema.migrateTo(4);

        assertThat(statusOf(schema.jdbc(), fresh)).isEqualTo("ISSUED");
        assertThat(statusOf(schema.jdbc(), redeemed)).isEqualTo("REDEEMED");
    }
}
```

`insertCoupon` and `statusOf` are private methods of the test with the
insert and the `select` of the listing above. An empty value is read
with `query((row, number) -> row.getString("code")).list().getFirst()`,
because `single()` refuses a `null`.

When a value of a closed list disappears, the same class has one more
test: nothing in the table names it any more. No other test asked for
here notices a partial index left behind. Leave it out when a split keeps
the old value.

```java
@Test
void nothingInTheTableNamesTheOldStatus() {
    try (var schema = new ScratchSchema(postgres).migrateTo(4)) {
        assertThat(schema.jdbc().sql("""
                select indexdef from pg_indexes where schemaname = current_schema() and tablename = 'coupon'
                union all
                select pg_get_constraintdef(oid) from pg_constraint where conrelid = 'coupon'::regclass
                union all
                select column_default from information_schema.columns
                where table_schema = current_schema() and table_name = 'coupon' and column_default is not null
                """).query(String.class).list()).isNotEmpty().noneMatch(text -> text.contains("'NEW'"));
    }
}
```

**When a constraint is replaced by another rule**
(`FreeCodeOfRedeemedCouponMigrationTest`,
`ChangeCouponPercentOffLimitsMigrationTest`) the test shows the old rule
before the migration and the new one after it. Each statement of a
`ScratchSchema` commits on its own, so a refused one can be followed by
others:

```java
@Test
void theCodeOfARedeemedCouponCanBeUsedAgain() {
    try (var schema = new ScratchSchema(postgres).migrateTo(3)) {
        insertCoupon(schema.jdbc(), "WELCOME", true);
        assertThatThrownBy(() -> insertCoupon(schema.jdbc(), "WELCOME", false))
                .isInstanceOf(DuplicateKeyException.class);

        schema.migrateTo(4);

        insertCoupon(schema.jdbc(), "WELCOME", false);
        assertThatThrownBy(() -> insertCoupon(schema.jdbc(), "WELCOME", false))
                .isInstanceOf(DuplicateKeyException.class);
    }
}
```

`insertCoupon` is a private method of the test, with
`case when :redeemed then now() end` as the value of `redeemed_at`.

For a `check`, the row inserted before the migration has a value the new
rule refuses, if there is an `update` for it, and the test reads what
became of it. After the migration, a value only the new rule accepts is
stored, if there is one, and a value only the old one accepted is refused
with a `DataIntegrityViolationException`.

**The four releases of section 3** add one method each to the same
class, and each also runs statements shaped like those of the release
before it against the new schema. That shows the migration leaves that
SQL working; it does not run two versions of the application side by
side. With
`V4` to `V7` as the four migrations:

```java
@Test
void addingTheVoucherCodeCopiesTheCodeOfExistingCoupons() {
    try (var schema = new ScratchSchema(postgres).migrateTo(3)) {
        var id = UUID.randomUUID();
        schema.jdbc().sql("""
                insert into coupon (id, code, percent_off, expires_at)
                values (:id, 'WELCOME', 10, now() + interval '7 days')
                """).param("id", id).update();

        schema.migrateTo(4);

        assertThat(schema.jdbc().sql("select voucher_code from coupon where id = :id").param("id", id)
                .query(String.class).single()).isEqualTo("WELCOME");
        // the release before still runs: it inserts without the new column and reads the old one
        var late = UUID.randomUUID();
        schema.jdbc().sql("""
                insert into coupon (id, code, percent_off, expires_at)
                values (:id, 'SPRING', 10, now() + interval '7 days')
                """).param("id", late).update();
        assertThat(schema.jdbc().sql("select code from coupon where id = :id").param("id", late)
                .query(String.class).single()).isEqualTo("SPRING");
    }
}

@Test
void requiringTheVoucherCodeFillsItForCouponsTheReleasesBeforeWrote() {
    try (var schema = new ScratchSchema(postgres).migrateTo(4)) {
        var created = UUID.randomUUID();
        var changed = UUID.randomUUID();
        // instances without the change wrote only the code, also after the new column existed
        schema.jdbc().sql("""
                insert into coupon (id, code, percent_off, expires_at)
                values (:id, 'WELCOME', 10, now() + interval '7 days')
                """).param("id", created).update();
        schema.jdbc().sql("""
                insert into coupon (id, code, voucher_code, percent_off, expires_at)
                values (:id, 'SPRING', 'SPRING', 10, now() + interval '7 days')
                """).param("id", changed).update();
        schema.jdbc().sql("update coupon set code = 'SUMMER' where id = :id").param("id", changed).update();

        schema.migrateTo(5);

        assertThat(schema.jdbc().sql("select voucher_code from coupon where id = :id").param("id", created)
                .query(String.class).single()).isEqualTo("WELCOME");
        assertThat(schema.jdbc().sql("select voucher_code from coupon where id = :id").param("id", changed)
                .query(String.class).single()).isEqualTo("SUMMER");
        // release 1 still runs: it writes both columns and reads the old one
        var late = UUID.randomUUID();
        schema.jdbc().sql("""
                insert into coupon (id, code, voucher_code, percent_off, expires_at)
                values (:id, 'AUTUMN', 'AUTUMN', 10, now() + interval '7 days')
                """).param("id", late).update();
        assertThat(schema.jdbc().sql("select code from coupon where id = :id").param("id", late)
                .query(String.class).single()).isEqualTo("AUTUMN");
    }
}

@Test
void theCodeIsNoLongerRequiredWhileRelease2StillWritesIt() {
    try (var schema = new ScratchSchema(postgres).migrateTo(6)) {
        // this release writes only the new column
        schema.jdbc().sql("""
                insert into coupon (id, voucher_code, percent_off, expires_at)
                values (:id, 'WELCOME', 10, now() + interval '7 days')
                """).param("id", UUID.randomUUID()).update();
        // release 2 still runs: it writes both columns and reads the new one
        schema.jdbc().sql("""
                insert into coupon (id, code, voucher_code, percent_off, expires_at)
                values (:id, 'SPRING', 'SPRING', 10, now() + interval '7 days')
                """).param("id", UUID.randomUUID()).update();

        assertThat(schema.jdbc().sql("select voucher_code from coupon order by voucher_code")
                .query(String.class).list()).containsExactly("SPRING", "WELCOME");
    }
}

@Test
void droppingTheCodeKeepsTheVoucherCodeOfExistingCoupons() {
    try (var schema = new ScratchSchema(postgres).migrateTo(6)) {
        var id = UUID.randomUUID();
        schema.jdbc().sql("""
                insert into coupon (id, voucher_code, percent_off, expires_at)
                values (:id, 'WELCOME', 10, now() + interval '7 days')
                """).param("id", id).update();

        schema.migrateTo(7);

        assertThat(schema.jdbc().sql("select voucher_code from coupon where id = :id").param("id", id)
                .query(String.class).single()).isEqualTo("WELCOME");
    }
}
```

When release 3 has no migration (the old column was already optional),
its method migrates to the version of release 2 instead.

**The mapping test during the four releases** shows what the code
writes, in the class that tests the mapping (`jdbc` is a `JdbcClient`
and `entityManager` a `TestEntityManager`, both `@Autowired`):

- Release 1: a new method saves, flushes and reads both columns with
  `JdbcClient`; they are equal. Where the model can change the value
  later, change it, save and flush again before reading. A second
  method inserts a row as the previous release does, without the new
  column, and loads it through the mapping.

  ```java
  @Test
  void writesTheCodeToBothColumnsWhileItIsBeingRenamed() {
      var coupon = newCoupon();

      coupons.save(coupon);
      entityManager.flush();

      assertThat(jdbc.sql("select count(*) from coupon where id = :id and voucher_code = code")
              .param("id", coupon.id().value()).query(Long.class).single()).isEqualTo(1);
  }
  ```

  ```java
  @Test
  void loadsACouponThePreviousReleaseWroteWithoutTheNewColumn() {
      var id = UUID.randomUUID();
      jdbc.sql("""
              insert into coupon (id, code, percent_off, expires_at)
              values (:id, 'WELCOME', 10, now() + interval '7 days')
              """).param("id", id).update();

      assertThat(coupons.findById(new CouponId(id))).get().extracting(Coupon::code).isEqualTo("WELCOME");
  }
  ```

  (`coupon.getId()`, `findById(id)` and `Coupon::getCode` where the
  model class is the entity. In `hexagonal`, when the aggregate does
  not receive the value in `restore` because it derives it, load the
  row through the port that does read the column, the views port of
  `cqrs`. A number is read as `Long.class` and compared with a `long`
  literal such as `1200L`.)
- Release 2: the first method stays; the second is removed, because the
  new column is required now and such a row cannot exist. The other
  tests follow the renamed accessors.
- Release 3: the first becomes `noLongerWritesTheOldCodeColumn`, and
  its query ends in `where id = :id and code is null` instead of
  comparing the two columns.
- Release 4: it is removed, with the injected fields nothing else
  uses.

SQL written by hand in other tests (an insert that prepares a row) names
both columns from release 2, only the new one from release 3.

## 6. Build

```bash
./mvnw -B clean verify
```

`clean` matters here: a migration file renamed or deleted while working
stays in `target/` without it, and Flyway then finds two migrations
with one version.

Expected: the build passes with no new `WARN` or `ERROR` lines; Flyway
reports the new version as applied; the tests pass, and their number
changed only by the ones written and removed now.

- "Schema-validation: missing column" or "wrong column type": the
  entity and the migration disagree. Fix whichever is wrong; never
  `ddl-auto`.
- "column … does not exist" from a test: SQL written by hand still
  names a renamed or dropped column. Search `src/` for it.
- "Migration checksum mismatch" on a developer's database: an applied
  migration was edited. Restore it and put the change in a new file.
- "Found more than one migration with version": two files share a
  number; renumber the new one. If only one file has it, run with
  `clean`.

## Without Python

Only reading the manifest uses Python; follow [manifest.md](manifest.md)
to read it by hand.
