# Generating a migration in a Java project

How a schema change is written for PostgreSQL with Flyway, and how the
JPA mapping follows it in each base. Naming and numbering of migration
files are in [java/migrations.md](java/migrations.md); package layouts
in [java/layouts.md](java/layouts.md).

`<base package>` is `project.base-package` from the manifest. The
examples change the `coupon` table of a `Coupon`.

Built: a required column with its check on `hexagonal` and `layered`,
and a `unique` constraint on `layered`.

**Not built yet:** the other kinds of change in section 1; the
three-step rename of section 3; `vertical-slice` and `modular-monolith`.

**Event sourcing:** not built yet. The event store table and the views
of event-sourced aggregates are changed by hand.

## Before you start

Run the build, make sure it passes, and note how many lines of its
output contain `WARN`, to compare at the end:

```bash
./mvnw -B verify
```

Then list `src/main/resources/db/migration/`, read the migrations that
created and changed the table, and read its mapping.

## 1. Kinds of change

| Change | Migrations | Also changes |
|---|---|---|
| Add an optional column | One | Mapping, model if it holds the value, test |
| Add a required column | One, with a value for existing rows | Mapping, model, test |
| Add an index | One | Nothing |
| Add a `unique` or `check` constraint | One; existing rows must already satisfy it | For a `check`, the model if it does not enforce the rule yet. For a `unique`, nothing here: see below. A test that breaks the constraint |
| Widen a type (`integer` to `bigint`, `varchar(n)` to a larger `n` or `text`) | One | Mapping and model if the Java type changes |
| Rename a column or a table | One if old code never runs against the new schema; otherwise three steps (section 3) | Mapping |
| Drop a column or a table | One, after the code stopped using it | Mapping and model, in an earlier step |
| Change the meaning or the format of stored values | One, with an `update` | Whatever reads the values |

## 2. Writing the migration

The file is `V<n>__<what_it_does>.sql` with the next number, as
[java/migrations.md](java/migrations.md) says. One file per change. Plain
PostgreSQL, lowercase.

**Add an optional column:**

```sql
alter table coupon add column note text;
```

**Add a required column.** In one statement with a default, which
PostgreSQL applies to existing rows without rewriting the table; then
drop the default if new rows must always provide the value:

```sql
alter table coupon add column max_uses integer not null default 1
    constraint coupon_max_uses_check check (max_uses > 0);
alter table coupon alter column max_uses drop default;
```

The new value then has to come from somewhere in the code. Ask the user
which callers provide it; a caller that has no value yet gets the one
the user names, and the summary lists those callers.

When the value for existing rows is computed, add the column as
nullable, fill it, then make it required:

```sql
alter table coupon add column code_upper text;
update coupon set code_upper = upper(code);
alter table coupon alter column code_upper set not null;
```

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
answer: once it exists, saving a duplicate fails with a persistence
exception that nothing maps. The check that refuses a duplicate politely
belongs in the use case that creates or renames (`generate-use-case`
describes it), with its exception mapped by `generate-endpoint`. If the
project has neither, say so in the summary. Ask whether values that
differ only in case or surrounding spaces count as the same; if they
do, the model must normalise them or the index must be on the
normalised expression.

If existing rows may break the new constraint, the migration fails and
nothing is applied. Agree with the user what happens to those rows and
put that `update` or `delete` before the constraint, in the same file.

**Rename, in one step:**

```sql
alter table coupon rename column code to voucher_code;
```

**Drop:**

```sql
alter table coupon drop column note;
```

Rules:

- Flyway runs each migration in a transaction on PostgreSQL: it applies
  completely or not at all. `create index concurrently` cannot run in a
  transaction; do not use it here, and tell the user if the table is
  large enough for a plain `create index` to matter.
- No statements that depend on the data of one environment (ids,
  customer names).
- Types and checks follow the same table as the rest of the project:
  `uuid`, `text`, `integer`, `bigint`, `boolean`,
  `timestamp with time zone`, `date`, `numeric(p, s)`; enums as
  `varchar(32)` with a `check (… in (…))`. A format the user wants
  the database to hold too is a regular expression check:
  `check (currency ~ '^[A-Z]{3}$')`. Adding a value to an enum
  means replacing that check: drop the constraint by name and add it
  again with the new list.
- A column that holds the id of another aggregate has no foreign key;
  the parts of an aggregate have one to their root.

## 3. Renames and removals while old code still runs

When instances with the previous code keep running during a release,
they must work against the new schema. Do the change in separate
releases, each with its own migration, and tell the user that only the
first is done now:

1. **Expand.** Add the new column, fill it from the old one, and make
   the code write both and read the new one.
2. **Switch.** When no instance writes only the old column, stop writing
   it.
3. **Contract.** Drop the old column.

A removal is steps 2 and 3: first the code stops using the column (and
the column becomes nullable if it was required), then a later release
drops it.

## 4. The mapping and the model

The build validates the mapping against the schema
(`spring.jpa.hibernate.ddl-auto: validate`), so a column the entity
expects and the database lacks stops the application. A column the
database has and the entity ignores is accepted, but a required one
without a default then breaks every insert.

Spring Boot maps a field `maxUses` to the column `max_uses` on its own;
add `@Column(name = …)` only when the names differ or the project's
other entities write it out.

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
known) are not changed here: list them in the summary. With the `cqrs` add-on, a view that should
show the new value changes in its record and in the views adapter; do
that only if the user asked for it.

An index, or a constraint the domain already enforces, changes no Java
code.

### Base `layered`

The model class in `model` is the entity: add the field, how it gets its
value, its rule and its getter there, and extend the model's unit test
and the repository test in `repository`. Request and response types in
`dto` are generated from the contract and are not changed here.

### Base `vertical-slice`

As `layered`; the entity is in `shared.<concept>` or in the feature that
owns it, with its tests in the matching test package.

### Base `modular-monolith`

The table belongs to one module and its name starts with the module
name. Follow the section of that module's base inside the module
package. All modules share one migration history: the next number is
the next for the whole project, and the file name says which module's
table changes (`V7__add_max_uses_to_orders_coupon.sql`). A migration
never touches tables of two modules.

## 5. Tests

**The mapping.** The test that stores and loads through the changed
mapping (the persistence adapter test in `hexagonal`, the
`@DataJpaTest` of the repository elsewhere) covers the change: extend
it as section 4 says. If the table has no such test, write one as
`add-persistence` would, in the matching test package:

```java
@DataJpaTest
@Import(TestcontainersConfiguration.class)
class CouponRepositoryTest {
```

with `DataJpaTest` from
`org.springframework.boot.data.jpa.test.autoconfigure` and, in
`hexagonal`, the adapter added to `@Import`.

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
lists every required column of the table.

**Existing rows.** The build applies every migration to an empty
database, so a migration that fills or fixes existing rows is not
exercised by it. Say so in the summary. Do not add test data to a
migration to work around it.

## 6. Build

```bash
./mvnw -B verify
```

Expected: the build passes with no new `WARN` lines; Flyway reports the
new version as applied; the tests pass.

- "Schema-validation: missing column" or "wrong column type": the
  entity and the migration disagree. Fix whichever is wrong; never
  `ddl-auto`.
- "Migration checksum mismatch" on a developer's database: an applied
  migration was edited. Restore it and put the change in a new file.
- "Found more than one migration with version": two files share a
  number; renumber the new one.

## Without Python

Only reading the manifest uses Python; follow [manifest.md](manifest.md)
to read it by hand.
