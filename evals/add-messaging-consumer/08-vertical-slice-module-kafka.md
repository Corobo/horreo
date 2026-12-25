# add-messaging-consumer 08: a feature of a vertical-slice module that reacts to an event

## Starting state

A copy of `examples/java-modular-monolith-shop` with one more module,
`loyalty`, whose base is `vertical-slice`: a `[[modules]]` entry, the
module package and the vertical-slice templates rendered as the
`scaffold-project` reference says, a `PointsEntry` entity with its
repository in `loyalty.shared.points` and its migration
(`loyalty_points_entry`), and a feature `awardpoints` that has only
`AwardPointsHandler.award(customerId)`. No messaging add-on. Docker
running.

## Prompt

> In the module loyalty, consume the event
> io.github.corobo.warehouse.shipment-dispatched.v1 from the Kafka topic
> warehouse.shipment-events, and award the customer the points of the
> order.

## Expected result

The agent sets up the shared pieces in the application's
`shared.messaging`, not in `loyalty.shared`, and gives the feature its
own listener with a consumer group that carries the module and the
feature.

## Checklist

- [ ] `horreo_manifest.py has-addon messaging-consumer` exits 0 with
      `broker = "kafka"` and `idempotency = "inbox"`.
- [ ] `Inbox`, `EventReader`, `InvalidEventException` and
      `MessagingConfiguration` are in `<base package>.shared.messaging`;
      there is no `loyalty.shared.messaging`.
- [ ] `AwardPointsListener` is in `loyalty.features.awardpoints`; its
      `CONSUMER` is `loyalty-award-points` and its group id the
      application name followed by `.loyalty-award-points`.
- [ ] In the module's `ArchitectureTest`, `MESSAGING` and the name of
      `Inbox` in `the_inbox_is_only_used_by_listeners` are those of
      `<base package>.shared.messaging`.
- [ ] `ShipmentEventsConsumingIntegrationTest`, in the module's test
      package, sends the same event id twice, the second time for another
      order, and finds one points entry, none for the other order and
      one inbox row of the feature's consumer; it finds the unreadable
      record in the dead-letter topic with the header of the group
      `shop.loyalty-award-points`.
- [ ] `./mvnw -B verify` passes with no `WARN` line and one
      `ERROR` line for each dead letter, besides the one of
      `MessagingConfigurationTest`;
      `ModularityTest` passes.
- [ ] A handler of the module that uses `Inbox` makes
      `the_inbox_is_only_used_by_listeners` fail.
