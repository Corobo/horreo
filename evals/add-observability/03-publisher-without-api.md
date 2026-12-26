# add-observability 03: a publisher with no API

## Starting state

A hexagonal service with `persistence` and a Kafka
`messaging-publisher`, and no `rest-api`, that publishes at least one
event. Docker running.

## Prompt

> Add tracing, metrics and health probes to this service.

## Expected result

The probes answer although the service has no API, and the traces hold
the requests and not the runs of the outbox relay.

## Checklist

- [ ] `pom.xml` has `spring-boot-starter-webmvc` and, for the tests,
      `spring-boot-starter-webmvc-test`.
- [ ] `ObservabilityConfiguration` has a bean that leaves out the runs of
      `OutboxRelay`, and no property turns off the traces of every
      scheduled task.
- [ ] `ObservabilityIntegrationTest` asks for `/no-such-resource` and
      passes; removing that bean makes it fail.
- [ ] `./mvnw -B verify` passes with no new warnings.
