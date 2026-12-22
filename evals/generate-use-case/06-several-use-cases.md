# generate-use-case 06: several use cases in one request

## Starting state

The `java-layered-catalog` example. Docker running.

## Prompt

> Add use cases to rename a product, to delete one and to list them all by
> name.

## Expected result

The agent lists the three, asks what it needs about all of them in one
round, and generates them one after another, each with its tests.

## Checklist

- [ ] There was one round of questions, and each use case was confirmed.
- [ ] The tests of each one and `ArchitectureTest` ran, and passed, before
      the next was started.
- [ ] The full build ran after the last one, and not after each.
