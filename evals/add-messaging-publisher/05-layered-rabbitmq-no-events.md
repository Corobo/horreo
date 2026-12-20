# add-messaging-publisher 05: RabbitMQ on a layered project, before any event

## Starting state

The `java-layered-catalog` example as committed: `persistence` and
`rest-api`, no ShedLock, no messaging. Docker running.

## Prompt

> Set this service up to publish integration events to RabbitMQ with the
> outbox. There are no events to publish yet.

## Expected result

The agent adds `spring-boot-starter-rabbitmq` (not the AMQP 1.0
starters), ShedLock with its migration, the outbox migration, the
envelope and an empty `Destinations` in `messaging`, the outbox, the
relay and `RabbitMessageSender` in `messaging.outbox`, the RabbitMQ
container in `TestcontainersConfiguration` and an `asyncapi.yaml` with
empty `channels` and `operations`. It writes no exchange bean, no
publisher component and no integration test: they come with the first
event, through `generate-domain-event`.

## Checklist

- [ ] `horreo_manifest.py has-addon messaging-publisher` exits 0 with
      `broker = "rabbitmq"` and `outbox = true`.
- [ ] `application.yaml` has `publisher-confirm-type: simple` under the
      existing `spring` key.
- [ ] The ShedLock migration has a lower number than the outbox one.
- [ ] `ArchitectureTest` has `broker_apis_are_only_used_by_messaging`.
- [ ] `Destinations` has no constant and there is no
      `MessagingConfiguration`.
- [ ] `./mvnw -B verify` passes with no `WARN` or `ERROR` line.
