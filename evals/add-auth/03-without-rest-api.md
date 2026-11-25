# add-auth 03: refused without an HTTP API

## Starting state

`examples/java-hexagonal-shipping` (`hexagonal` with `cqrs`,
`persistence`, `messaging-consumer` and `projections`; no `rest-api`).

## Prompt

> Add Keycloak security.

## Expected result

The agent stops before changing anything, because `auth` requires
`rest-api`, and offers `add-rest-api` first.

## Checklist

- [ ] No file in the project changed (`git status` is clean).
- [ ] The answer names `add-rest-api` and says why.
- [ ] `horreo.toml` has no `[addons.auth]`.
