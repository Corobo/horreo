# generate-domain-event 03: public event between modules

## Starting state

The `java-modular-monolith-shop` example (no messaging add-ons). Docker
running.

## Prompt

> The payments module must know when a return request is received in orders.

## Expected result

The agent settles that the audience is another module, writes a public
record in the `orders` package with JDK types, a method on the module's
outbound events port and its adapter with `ApplicationEventPublisher`, and a
test that observes the event.

## Checklist

- [ ] The agent did not ask for `messaging-publisher`.
- [ ] The event record is in `…shop.orders`, has no version suffix and no
      domain types.
- [ ] The domain and the use case do not import the public event.
- [ ] `ModularityTest` passes.
- [ ] The summary names `generate-event-handler` for the payments module.
