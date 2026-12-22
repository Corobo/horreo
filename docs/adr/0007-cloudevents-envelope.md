# 0007. One CloudEvents-compatible envelope for every broker

Status: accepted

## Context

Services generated with horreo publish and consume integration events over
Kafka or RabbitMQ. Consumers need the same metadata whatever the broker:
a unique id for idempotency, the event type to dispatch on, the subject to
order by, when it happened and who produced it. If each broker binding
invents its own headers, a service cannot switch brokers, and a consumer
cannot be written once.

CloudEvents 1.0 is a CNCF specification for exactly this metadata, with
bindings for Kafka and AMQP and an AsyncAPI-friendly JSON format.

## Decision

Every integration event travels in one envelope whose attributes are those
of CloudEvents 1.0:

| Attribute | Value |
|---|---|
| `specversion` | `1.0` |
| `id` | A UUID, unique per event; the inbox key |
| `source` | The producing service, as `/<project name>` |
| `type` | `<base package>.<event name>.v<major>`, for example `io.github.corobo.shop.orders.order-placed.v1` |
| `subject` | The id of the aggregate the event is about |
| `time` | When the change happened (RFC 3339) |
| `datacontenttype` | `application/json` |
| `data` | The integration event payload |

  This is the default format of `type`; a project may choose another
  ([0028](0028-a-project-may-choose-the-format-of-its-event-types.md)).
- The envelope is sent in **structured mode**: the whole envelope is the
  JSON message body, with content type `application/cloudevents+json`.
  The body is identical on Kafka and RabbitMQ.
- The payload is versioned through the major version in `type`. A
  breaking change publishes a new type alongside the old one until
  consumers have moved.
- On Kafka the record key is the `subject`, so events of one aggregate
  stay in one partition and in order.
- On RabbitMQ the routing key is the `type`.
- Each service documents the events it publishes or consumes in
  `src/main/resources/asyncapi.yaml`, which the messaging add-ons create
  and keep up to date.
- The envelope is a small record in the project, not the CloudEvents SDK.

## Consequences

- One consumer implementation parses events from either broker.
- Payloads are plain JSON, readable in any broker console.
- The envelope can be read by any CloudEvents-aware tool, and can be
  replaced by the SDK later without changing what is on the wire.
- Structured mode repeats the metadata inside the body instead of in
  broker headers, so routing and filtering by attribute need the body or
  the routing key.

## Alternatives considered

- **Binary mode** (attributes as `ce_` headers, payload as the body).
  Lighter for filters, but the headers differ between the Kafka and AMQP
  bindings, which is what this decision tries to avoid.
- **The CloudEvents Java SDK.** Correct and complete, but one more
  dependency set per broker and a heavier API for what is a seven-field
  record.
- **A custom envelope.** Nothing gained over a published standard.
