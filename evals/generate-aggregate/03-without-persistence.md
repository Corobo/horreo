# generate-aggregate 03: no storage without the add-on

## Starting state

A `hexagonal` project scaffolded with no add-ons.

## Prompt

> Model a coupon that can be redeemed once before it expires.

## Expected result

The agent says before starting that nothing will store the coupon, then
writes the domain model, its unit tests and the repository port only.

## Checklist

- [ ] The agent stated that `persistence` is not applied and what that
      means.
- [ ] No entity, adapter, migration or integration test was written, and
      `pom.xml` is unchanged.
- [ ] No in-memory fake was written (the first use case adds it).
- [ ] The summary suggests `add-persistence` and `generate-use-case`.
