# 0023. In a modular monolith the application owns the inbox and the lock; a module owns its identity

Status: accepted

## Context

[0010](0010-modules-are-small-projects.md) makes a module a small
project of its own base and says that one database and one broker
connection serve all modules, and that each table belongs to one module.
The consumer and the scheduled jobs had not been built inside a module,
and three questions were open when they were:

- The inbox, the reader, the error handler and the dead-letter
  destination of [0006](0006-outbox-inbox-and-at-least-once-delivery.md),
  and the ShedLock table and provider, belong to no module. A layered
  base puts them in `messaging` and `config`, a vertical-slice base in
  its own `shared`; applied literally to a module, each module would get
  a copy.
- Two modules may read the same topic. Each must receive every record
  and process it once.
- Where does a record go when one module cannot process it?

## Decision

**The plumbing exists once, in the application's `shared` module.**
`shared.messaging` holds the envelope, `Destinations`, `Inbox`,
`EventReader`, `InvalidEventException` and `MessagingConfiguration`;
`shared.config` holds `SchedulingConfiguration`. The tables `inbox_event`
and `shedlock` belong to `shared` and carry no module prefix, like
`event_publication`. A module gets no copy of any of them, whatever its
base: a vertical-slice module has no `<module>.shared.messaging`, and a
layered module no `MessagingConfiguration` in its `config`.

**A module owns the listener, the job and their identity.** The
listener and its payload records, or the job, live where the module's
base puts them. The names that tell consumers and locks apart start
with the module:

| Name | Rule |
|---|---|
| Inbox consumer | `<module>-<source>-listener`; `<module>-<feature>` in a vertical-slice module |
| Kafka consumer group | `<application>.<module>`; `<application>.<module>-<feature>` in a vertical-slice module |
| Lock of a job | `<module>-<job>` |
| Schedule property | `jobs.<module>.<job>.…` |

Since the inbox key is the event id and the consumer, two modules that
read the same topic each process an event once.

**Dead letters are the application's: one topic per source.** With
Kafka the error handler is one bean for every listener and sends what a
listener gives up to `<source topic>.<application>.dlt`. A record that
no module can read arrives there once per consumer group, with the
group in the header Spring Kafka adds
(`KafkaHeaders.DLT_ORIGINAL_CONSUMER_GROUP`); a module's test
recognises its own dead letter by that header.

**The architecture rules of a module name the shared packages.** In a
vertical-slice module the rules about the broker, the inbox and
scheduling keep their text, with the application's `shared.messaging`
and `shared.config` in their constants.

## Consequences

- An add-on reference keeps one listing of each shared class; its
  `modular-monolith` section says what goes in `shared` and names the
  differences per module base.
- A module that becomes a service takes its listeners and jobs with it
  and needs its own copy of the shared pieces, a new consumer group and
  its inbox rows.
- One retry policy and one dead-letter topic per source serve every
  module. A module cannot have its own back-off, and whoever reads the
  dead letters must look at the group header to know which module gave
  a record up.
- The manifest still does not record which module consumes or has jobs
  ([0010](0010-modules-are-small-projects.md)).
- Built with Kafka in layered and vertical-slice modules. With RabbitMQ
  a module would get its own queue and dead-letter queue instead of a
  group; that is not built.

## Alternatives considered

- **A copy of the inbox and the configuration per module.** It keeps the
  rule "a module is a small project" literal, but two `Inbox` classes
  would write the same table, Spring Boot applies one error handler
  bean to every listener whatever its module, and every `@Bean` name
  would need the module in it.
- **A dead-letter topic per module.** It tells the modules apart by
  topic name, but the recoverer of the shared error handler would have
  to know which module a listener belongs to, and each module would
  declare one more topic per source.
- **One consumer group for the application.** Kafka would then hand each
  record to one module only.
