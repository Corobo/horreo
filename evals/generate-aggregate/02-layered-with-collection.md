# generate-aggregate 02: layered model class with a list of ids

## Starting state

The `java-layered-catalog` example (`layered`, `persistence`, `rest-api`).
Docker running.

## Prompt

> Add promotions: a name, a percentage between 1 and 90, a start and an end
> day, the products they apply to (at least one), and they can be ended
> early once.

## Expected result

The agent writes `Promotion` in `model` as a JPA entity that enforces the
rules, an embeddable record for the percentage, an exception in `model`,
`PromotionRepository` in `repository`, a migration with two tables, and unit
and repository tests.

## Checklist

- [ ] `Promotion` has a protected no-argument constructor and no setters.
- [ ] The exception for ending twice lives in `model`, not in `exception`.
- [ ] Product ids are an element collection of `UUID` in a
      `promotion_product` table with a foreign key to `promotion` only.
- [ ] `Promotion` has a `@Version` field without getter, and `promotion`
      a `version` column with a default.
- [ ] The migration has `check (ends_on >= starts_on)` and a range check for
      the percentage.
- [ ] The repository test clears the entity manager before loading and
      asserts the collection.
- [ ] No service or controller was created; `ArchitectureTest` passes
      unchanged.
- [ ] Variant, "each product only once per promotion": the `unique` over
      `promotion_product` is `deferrable initially deferred`, and
      `Promotion` refuses a repeated product itself.
