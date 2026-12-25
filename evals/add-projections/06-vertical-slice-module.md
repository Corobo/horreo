# add-projections 06: a projection kept by a feature of a vertical-slice module

## Starting state

The result of [add-scheduled-jobs 05](../add-scheduled-jobs/05-vertical-slice-module-job.md):
a copy of `examples/java-modular-monolith-shop` with a vertical-slice
module `loyalty` whose feature `awardpoints` reads
`warehouse.shipment-events` with Kafka. Then `cqrs` in that module (its
handlers renamed `…CommandHandler` and `…QueryHandler`, the two rules)
and `[addons.cqrs]` in the manifest. Docker running.

## Prompt

> In the module loyalty, keep the delivery status of each order from
> the shipment events: shipment-dispatched sets the tracking code and
> when it was dispatched, shipment-delivered (new, same topic) sets when
> it was delivered. The status is IN_TRANSIT after a dispatch and
> DELIVERED after a delivery. One query by order id. Keep awarding the
> points.

## Expected result

The agent writes a new feature of the module with its own listener and
projector, the store in the module's own `shared`, and a query feature.
The feature `awardpoints` and the application's `shared.messaging` do
not change.

## Checklist

- [ ] `horreo_manifest.py has-addon projections` exits 0.
- [ ] The table is `loyalty_delivery_status`.
- [ ] `DeliveryStatusStore`, its change and its view are in
      `loyalty.shared.deliverystatus`, not in the application's
      `shared`.
- [ ] `TrackDeliveryStatusListener`, in
      `loyalty.features.trackdeliverystatus`, has
      `CONSUMER = "loyalty-track-delivery-status"` and the group id
      `"${spring.application.name}." + CONSUMER`; it imports
      `Destinations`, `EventReader` and `Inbox` from
      `<base package>.shared.messaging`.
- [ ] `asyncapi.yaml` names the consumer group
      `shop.loyalty-track-delivery-status` next to the one of
      `awardpoints`.
- [ ] A new test in the module's
      `ShipmentEventsConsumingIntegrationTest` sends the delivery before
      the dispatch and the dispatch twice, and finds `DELIVERED` with
      the tracking code, one row and one inbox row of the new consumer;
      the existing tests are unchanged, except that the test of the
      outage gets four failures more.
- [ ] `./mvnw -B verify` passes with no `WARN` line and one
      `ERROR` line for each dead letter, besides the one of
      `MessagingConfigurationTest`;
      `ModularityTest` and the `ArchitectureTest` of every module pass.
- [ ] A `…CommandHandler` of the module that uses the store makes
      `command_handlers_do_not_read_projections` fail.
