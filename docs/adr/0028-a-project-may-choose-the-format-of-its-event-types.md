# 0028. A project may choose the format of its event types

Status: accepted

## Context

[ADR 0007](0007-cloudevents-envelope.md) fixed the `type` of an event as
`<base package>.<event name>.v<major>`, with the event in kebab case:
`io.github.corobo.shop.orders.order-placed.v1`. CloudEvents recommends a
reverse-DNS prefix and leaves the rest open, and many teams already have
a convention, such as `orders.order.placed.v1`.

`add-messaging-publisher` asked for the name of each event but not for
the format of the type, so such a team had to edit every type by hand,
and `generate-domain-event` would write the next one in horreo's format
again. The type is a public contract: once consumers depend on it, it is
expensive to change.

## Decision

**`messaging-publisher` has an `event-type` option: a format with
placeholders.** Its default is the format of ADR 0007.

```toml
[addons.messaging-publisher]
broker = "kafka"
outbox = true
event-type = "{service}.{aggregate}.{change}.v{major}"
```

The placeholders are `{base-package}`, `{service}`, `{event-name}`,
`{aggregate}`, `{change}` and `{major}`. The validator asks for two
things, because without them the format does not work:

- `{major}`: the payload is versioned through the type (ADR 0007), so a
  type without it leaves no way to publish a breaking change.
- `{event-name}`, or `{aggregate}` and `{change}` together: otherwise two
  events of the service could have the same type.

It accepts no spaces or wildcards, since RabbitMQ routes by the type.

**The option is about what the service publishes.** What it consumes, and
the commands a saga sends, are named by the contract of the other
service, as they already were.

**The events a service already publishes win over the option**, so
neither editing the manifest nor running a skill again renames a
published event. A new event follows them too: a service has one format,
and changing it is a change of its contract, not of a setting.

## Consequences

- Existing manifests are valid and mean the same; `schema` stays 1.
- The listings of the references keep the default format, and one section
  says how to write another.
- RabbitMQ consumers that bind to a prefix need the producer's types to
  share one that ends in a dot. A format that starts with the aggregate,
  or separates its parts with another character, needs a binding per type
  or aggregate.
- In a modular monolith only the base package tells the modules apart. A
  `{module}` placeholder can be added when somebody needs it.
- `adopt-project` does not guess the format of an adopted project: it
  leaves the option out, and the types it already publishes decide.

## Alternatives considered

- **A closed list of formats**: simpler to check, and it would need a new
  value for each team that does not fit.
- **Asking for the full type of each event**: no option to record, but
  nothing keeps the second event consistent with the first.
- **Formats for topics and exchanges too**: nobody has asked for it, and
  their names are already shown and confirmed when they are created.
