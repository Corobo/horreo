# scaffold-project 04: vertical slice service

## Starting state

An empty directory. JDK 25 and Python 3.11+ available.

## Prompt

> Scaffold inventory-service for com.acme with vertical slice
> architecture. No add-ons for now.

## Expected result

The agent recognises "vertical slice" as the `vertical-slice` base,
confirms the summary and generates the two top-level packages and the
architecture test. It creates no feature: features are use cases, added
later.

## Checklist

- [ ] `horreo_manifest.py validate` exits 0 and
      `horreo_manifest.py get architecture.base` prints `vertical-slice`.
- [ ] Packages `features` and `shared` exist under `com.acme.inventory`,
      each with only a `package-info.java`.
- [ ] `./mvnw -B verify` succeeds with 4 tests and no warnings.
- [ ] A class in `features.a` that uses a class of `features.b` makes
      `ArchitectureTest` fail.
- [ ] A class in `shared` that uses a class of a feature makes
      `ArchitectureTest` fail.
- [ ] A class in a third top-level package, such as `util`, makes
      `ArchitectureTest` fail.
