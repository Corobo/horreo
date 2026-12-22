# 0027. A project may choose its versions, and records them in the manifest

Status: accepted

## Context

horreo pins every version it writes in one table, `versions.md`, and
verifies them together in its examples. A user who wanted another one, a
newer patch of Spring Boot or the PostgreSQL release their production
runs, had no place to say it: the skills said "do not use a version that
is not in these tables".

Editing the generated files works for what is there already. It does not
reach what a later skill writes: `add-persistence` puts the PostgreSQL
tag in the tests, and `add-container-setup` puts it in `compose.yaml`,
weeks later and in another conversation. The choice has to be recorded
where every skill looks.

## Decision

**`horreo.toml` has an optional `[versions]` table** with the versions
the user chose, by component:

```toml
[versions]
postgres = "17.12-alpine"
```

The components are listed in the catalog, next to the language. The
validator rejects a component that is not there, a value without the form
of a version, and another major of Spring Boot, which the templates are
not written for. It works without the network, so the skill is the one
that checks that the exact version exists.

**A skill takes the first that exists**: what the project's files (or its
parent POM) already have, `[versions]`, the table. The files come first
because they are what the project builds with, and because a parent POM
decides for all its modules.

**The default does not change.** Nobody is asked for versions one by one:
`scaffold-project` shows the ones it will use and the user may change
them. Without the table, the output is the same as before.

The rule is written once, in the shared `versions.md` that every skill
already follows.

## Consequences

- Existing manifests are valid and mean the same, so `schema` stays 1. A
  manifest with `[versions]` is rejected by horreo 0.3.0 and older, as one
  with a newer add-on would be.
- horreo verifies only the versions of its tables. A chosen one is
  checked by the build of the project, or by its `compose.yaml` for an
  image the tests do not use, and the skills say so.
- Java is not in the table: `[stack].java` already records it, with the
  versions the catalog supports. The JDK and JRE images follow it.
- GitHub Actions and the Maven Wrapper are left out; nobody has needed
  them.

## Alternatives considered

- **Only the files, without a record**: a skill that writes a component
  for the first time has nothing to read.
- **Placeholders for every version in the templates and references**:
  the listings would stop being code that can be read, copied and checked
  against the table, for a case most projects do not have.
- **An option on each add-on** (`[addons.persistence] version = …`): the
  same image is used by several skills, and Spring Boot, Maven and
  ArchUnit belong to no add-on.
