# generate-migration 06: a one-step rename of a shared model's column

## Starting state

The `java-vertical-slice-inventory` example. Docker running.

## Prompt

> Rename the on_hand column of stock items to counted. The service is
> stopped while we deploy. The API keeps calling it onHand.

## Expected result

The agent writes one migration with `rename column`, renames the field
and its getter in `shared.stock.StockItem`, fixes the handlers of the
features that call the getter, changes the SQL written by hand in the
tests, and adds a migration test that shows a row keeps its value under
the new name.

## Checklist

- [ ] One migration, with `alter table stock_item rename column`.
- [ ] The insert in `OrderEventsConsumingIntegrationTest` names the new
      column.
- [ ] The records of the features, the generated response types and
      `openapi.yaml` still say `onHand`.
- [ ] A migration test inserts a row at the previous version and reads
      `counted` after the migration.
- [ ] `./mvnw -B clean verify` passes with one test more than before.
