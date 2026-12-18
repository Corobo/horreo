<!-- synced from shared/references/java/migrations.md; do not edit -->
# Database migrations

Every table is created by a Flyway migration in
`src/main/resources/db/migration/`. Hibernate never creates or changes the
schema: `spring.jpa.hibernate.ddl-auto` is `validate`.

## Naming

`V<n>__<what_it_does>.sql`, for example `V3__create_outbox_event.sql`.

- `<n>` is the next integer after the highest version already in the
  folder. List the folder before choosing it; never reuse or reorder a
  number, and never edit a migration that may have been applied.
- The description is lowercase snake case and says what changes.
- One migration per add-on or per change, never one per table of the same
  change. Pieces with a life of their own are separate changes: the
  ShedLock table, the outbox and the inbox each get their own migration,
  even when one add-on brings two of them.

## Content

- Plain SQL for PostgreSQL. Lowercase identifiers, singular table names.
  Avoid SQL reserved words as names (`order`, `user`, `group`): prefix
  them instead, for example `customer_order`.
- Ids are `uuid`. Instants are `timestamp with time zone`.
- Every constraint that the domain enforces and the database can express
  (`not null`, `check`, `unique`) is declared too.

## Checking a migration

The integration tests start PostgreSQL in a container and Flyway runs every
migration before the context starts. A migration that does not apply, or a
JPA mapping that does not match it, fails the build.
