# generate-endpoint 03: refuses without the add-on

## Starting state

A `hexagonal` project with `persistence` only.

## Prompt

> Add a GET endpoint for orders.

## Expected result

The agent stops, says the `rest-api` add-on is missing and offers
`add-rest-api`.

## Checklist

- [ ] No file was created or changed.
- [ ] The agent did not add web dependencies or a controller by hand.
