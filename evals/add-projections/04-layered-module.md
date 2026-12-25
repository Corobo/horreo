# add-projections 04: a projection in a layered module, fed by its listener and by another module

## Starting state

The result of [add-scheduled-jobs 04](../add-scheduled-jobs/04-layered-module-job.md):
a copy of `examples/java-modular-monolith-shop` with a layered module
`notifications` that reads `warehouse.shipment-events` with Kafka. Then
`cqrs` in that module (`NotificationCommandService` in
`service.command`, a query service in `service.query`, the two rules)
and `[addons.cqrs]` in the manifest. Docker running.

## Prompt

> In the module notifications, keep the delivery status of each order
> from the shipment events: shipment-dispatched (already handled) sets
> the tracking code and when it was dispatched, shipment-delivered (new,
> same topic) sets when it was delivered. The status is IN_TRANSIT
> after a dispatch and DELIVERED after a delivery. One query by order
> id.

Then, as a second request:

> Start the same delivery status when the order is placed: feed it also
> from the OrderPlaced event of the orders module, with the status
> PLACED.

## Expected result

The agent adds the projector, the store and the query service to the
module, calls the projector from the module's existing listener, and
for the second request adds a listener of the module event next to the
projector. Nothing is added to `shared`.

## Checklist

- [ ] `horreo_manifest.py has-addon projections` exits 0 after the
      first request; the second request does not change the manifest.
- [ ] The table is `notifications_delivery_status`, with nullable fact
      columns, `status` and `last_event_at`.
- [ ] `DeliveryStatusProjector` and the facts are in
      `notifications.service.projection`; `DeliveryStatusStore`, its
      change and its row in `notifications.repository`; the query
      service and the view in `notifications.service.query`.
- [ ] `ShipmentEventsListener` keeps its `CONSUMER` and its group, and
      its dispatch `case` still sends the notification.
- [ ] A test in the module's `ShipmentEventsConsumingIntegrationTest`
      sends the delivery before the dispatch and the dispatch twice,
      and finds the status `DELIVERED` with the tracking code, one row
      and one inbox row of the module's consumer.
- [ ] After the second request a class in
      `notifications.service.projection` has a method annotated with
      `@ApplicationModuleListener`, and a test publishes `OrderPlaced`
      twice inside a transaction and finds one row with `PLACED`.
- [ ] `./mvnw -B verify` passes with no `WARN` line and one
      `ERROR` line for each dead letter, besides the one of
      `MessagingConfigurationTest`;
      `ModularityTest` and the `ArchitectureTest` of every module pass.
- [ ] A command service of the module that uses the projector makes
      `command_services_do_not_depend_on_projections` fail, and a class
      of `repository` that uses the view makes
      `layers_are_only_accessed_from_the_layer_above` fail.
