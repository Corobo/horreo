# add-auth 02: layered API, token only

## Starting state

`examples/java-layered-catalog` (`layered` with `persistence` and
`rest-api`). Docker running.

## Prompt

> Only authenticated callers may use the catalog API.

## Expected result

The agent asks about roles, proposes none, and secures every operation
with a valid token only. The realm has the single user `user`.

## Checklist

- [ ] `SecurityConfiguration` is in `config` and is `public`.
- [ ] `application.yaml` has `audiences` with the project's name as the
      default, and the client of the realm has the audience mapper; the
      summary says that a real identity provider must issue it.
- [ ] Every operation lists `'401'` and `'503'`, and none is open.
- [ ] No controller method has `@PreAuthorize`; the contract has no
      `Forbidden` response.
- [ ] The existing `ProductControllerTest` passes with `.with(jwt())`
      and a new test answers 401 without a token.
- [ ] `ProductsApiIntegrationTest` sends
      tokens from `AccessTokens`.
- [ ] `ApplicationTests` and the repository tests start without a
      Keycloak container.
- [ ] `./mvnw -B verify` passes with no warnings but the one of
      `SecurityErrorsTest`.
