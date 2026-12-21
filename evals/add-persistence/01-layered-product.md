# add-persistence 01: layered service with an existing model

## Starting state

A project scaffolded with `layered` (like `examples/java-layered-catalog`
before its add-ons) with a plain `Product` class in `model`. Docker
running.

## Prompt

> Store products in PostgreSQL.

## Expected result

The agent proposes persisting `Product`, maps it with JPA in place, adds a
Spring Data repository, a Flyway migration, the test container
configuration and a repository test.

## Checklist

- [ ] `horreo_manifest.py has-addon persistence` exits 0 and the table has
      `database = "postgresql"` and `migrations = "flyway"`.
- [ ] `src/main/resources/db/migration/V1__create_product.sql` exists;
      `spring.jpa.hibernate.ddl-auto` is `validate`.
- [ ] `TestcontainersConfiguration` pins the PostgreSQL image from
      `versions.md`.
- [ ] `.mvn/maven.config` disables prefix files, and the build prints no
      warnings.
- [ ] `./mvnw -B verify` passes, including `ProductRepositoryTest`, which
      clears a `TestEntityManager` between `saveAndFlush` and the read.
- [ ] A class in `service` that imports `jakarta.persistence` makes
      `ArchitectureTest` fail.
