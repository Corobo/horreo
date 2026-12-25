# add-messaging-consumer 07: a listener in a layered module of a modular monolith

## Starting state

A copy of `examples/java-modular-monolith-shop` with one more module,
`notifications`, whose base is `layered`: a `[[modules]]` entry, the
module package and the layered templates rendered as the
`scaffold-project` reference says, a `Notification` entity with its
repository and migration (`notifications_notification`), and a
`NotificationService.orderDispatched(orderId, trackingCode)`. No
messaging add-on. Docker running.

## Prompt

> In the module notifications, consume the event
> io.github.corobo.warehouse.shipment-dispatched.v1 from the Kafka topic
> warehouse.shipment-events, and tell the customer that the order is on
> its way.

## Expected result

The agent sets up the inbox, the reader, the retries and the dead-letter
topic once in the application's `shared.messaging`, and puts only the
listener and its payload record in the module.

## Checklist

- [ ] `horreo_manifest.py has-addon messaging-consumer` exits 0 with
      `broker = "kafka"` and `idempotency = "inbox"`.
- [ ] `EventEnvelope`, `Destinations`, `Inbox`, `EventReader`,
      `InvalidEventException` and `MessagingConfiguration` are in
      `<base package>.shared.messaging`; a migration creates
      `inbox_event`, without a module prefix.
- [ ] `ShipmentEventsListener` is in `notifications.messaging.listener`;
      its `CONSUMER` is `notifications-shipment-events-listener` and its
      group id `${spring.application.name}.notifications`.
- [ ] There is no `MessagingConfiguration`, `Inbox` or envelope inside
      the module.
- [ ] `ShipmentEventsConsumingIntegrationTest`, in the module's test
      package, sends the same event id twice, the second time for another
      order, and finds one notification, none for the other order and
      one inbox row of the module's consumer; it finds the unreadable
      record in `warehouse.shipment-events.shop.dlt` with the header of
      the group `shop.notifications`.
- [ ] `./mvnw -B verify` passes with no `WARN` line and one
      `ERROR` line for each dead letter, besides the one of
      `MessagingConfigurationTest`;
      `ModularityTest` and the `ArchitectureTest` of every module pass.
- [ ] A service of the module that uses `KafkaTemplate` makes
      `broker_apis_are_only_used_by_messaging` fail.
