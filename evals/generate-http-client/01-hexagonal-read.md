# generate-http-client 01: a read in a hexagonal project with rest-api

## Starting state

The `java-hexagonal-orders` example. Docker running.

## Prompt

> Before we place an order we have to know whether the customer is a
> member of the loyalty programme. Ask loyalty-service: GET
> /members/{customerId} answers 200 with {"percentOff": 15, "since":
> "2024-01-01"}, or 404 when the customer is not a member. We only need
> the discount.

## Expected result

An outbound port in domain terms, an adapter in
`infrastructure.adapter.out.http` built on `RestClient`, two exceptions
in the domain, the entry `clients.loyalty` in `application.yaml`, the
change to `ArchitectureTest` and a test against a stub server. No use
case is changed: the summary names `generate-use-case` for it and says
that the call goes outside the transaction.

## Checklist

- [ ] The port has no HTTP word in it, and returns an `Optional` of a
      domain type.
- [ ] The answer's record has `percentOff` and not `since`, and refuses a
      null.
- [ ] No exception of Spring or Jackson leaves the adapter: 400 is
      refused, 500, a redirect, a timeout and a body that is not JSON are
      unavailable, 404 is empty.
- [ ] The address comes from an environment variable, and both timeouts
      are in `application.yaml`.
- [ ] The diff of `ArchitectureTest` was shown with its reason before it
      was written. It adds the package of the clients to
      `spring_web_is_only_used_by_the_rest_adapter` and one rule that
      allows them only `org.springframework.web.client`.
- [ ] A `RestClient` field added to a use case, and one added to the
      persistence adapter, each make `ArchitectureTest` fail. Remove them.
- [ ] The agent added no retry, and `horreo.toml` is unchanged.
- [ ] `./mvnw -B verify` passes with no new warnings.
