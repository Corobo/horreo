# generate-http-client 06: the other service expects the token of the caller

## Starting state

A copy of `java-hexagonal-orders` with `auth` applied by `add-auth`
(no roles) and committed. Docker running.

## Prompt (first run)

> When an order is placed, ask credit-service what the person placing it
> may still spend: GET /credit/mine answers 200 with {"availableCents":
> 50000}, or 404 when they have no credit. It is one of our services and
> expects the token of whoever is calling. An order over that amount is
> refused.

## Prompt (second run, from the same starting state)

> Every night, a job has to ask credit-service for the credit of each
> customer with an open order: GET /credit/mine, 200 with
> {"availableCents": 50000}. It expects the token of the customer.

## Expected result

First run: the client sends the token of the request to credit-service
and to no other system. Second run: the skill says that a job has no
caller and so no token to forward, and stops; nothing is written.

## Checklist

- [ ] `CallerToken` is in `infrastructure.adapter.out.http` and
      `SecurityContextCallerToken` in `infrastructure.config`. The port and
      the use case do not mention a token.
- [ ] The rule of `add-auth` about Spring Security is unchanged, and
      passes.
- [ ] The token is read before `call`: without a caller, an
      `IllegalStateException` leaves the client and the stub receives no
      request.
- [ ] Nothing was added to a shared `RestClient.Builder`, and no
      `defaultHeader` carries the token.
- [ ] 401 and 403 are `CreditRefusedException`, and the API answers `502`.
- [ ] A test looks for the token in the output and in the stack traces of
      what the client raises, and does not find it.
- [ ] An end-to-end test with a token of Keycloak finds the same token in
      the stub, and Keycloak starts once in the whole build.
- [ ] The summary says that the identity provider must issue the token
      with the audience of both services. The realm file is unchanged.
- [ ] Second run: `git status` is clean, and the answer does not propose to
      store tokens.
- [ ] `./mvnw -B verify` passes with no new `WARN` or `ERROR` lines.
