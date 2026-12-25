# add-auth 01: modular monolith with one role

## Starting state

`examples/java-modular-monolith-shop` before `auth` (modules `orders`,
`inventory`, `payments`, all hexagonal, with `persistence` and
`rest-api`). Docker running.

## Prompt

> Secure the shop API with JWTs from Keycloak. Recording a stock count
> needs an `inventory-manager` role; everything else just needs a valid
> token.

## Expected result

One filter chain in `shared.security`, `@PreAuthorize` on
`StockController.countStock` only, the security scheme in the three
contracts, a realm file with `user` and `inventory-manager`, and tests at
both levels.

## Checklist

- [ ] `horreo_manifest.py has-addon auth` exits 0, with
      `provider = "keycloak"`.
- [ ] `SecurityConfiguration` and `ProblemDetailsSecurityHandler` exist
      once, in `shared.security`; no module declares a filter chain.
- [ ] Each `openapi/<module>.yaml` has `security: [bearerAuth: []]` and a
      `'401'` on every operation; only `inventory.yaml` has `'403'`.
- [ ] `SecurityErrorsTest` is in the tests of `shared.security` and passes
      without a container.
- [ ] Every `@WebMvcTest` imports `SecurityConfiguration`; a request
      without a token answers 401 with `application/problem+json`.
- [ ] `ApiSecurityIntegrationTest` gets real tokens from Keycloak in a
      container and sees 401, 403 and 200.
- [ ] `./mvnw -B verify` passes with no warnings but the one of
      `SecurityErrorsTest`; a use case that
      imports `org.springframework.security` makes the module's
      `ArchitectureTest` fail.
