# scaffold-project 02: clean architecture naming

## Starting state

An empty directory. JDK 25 and Python 3.11+ available.

## Prompt

> Scaffold billing-service (group io.example) using clean architecture.

## Expected result

The agent recognises "clean architecture" as the `clean` naming variant of
the `hexagonal` base, not as a separate base.

## Checklist

- [ ] `horreo.toml` has `base = "hexagonal"` and `naming = "clean"`.
- [ ] Packages `entity`, `usecase.boundary.in`, `usecase.boundary.out`,
      `usecase.interactor`, `adapter.in`, `adapter.out` and
      `framework.config` exist; there is no `domain` or `infrastructure`
      package.
- [ ] `ArchitectureTest` refers to the `clean` package names.
- [ ] `./mvnw -B verify` succeeds.
