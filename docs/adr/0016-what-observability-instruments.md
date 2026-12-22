# 0016. Traces and metrics over OTLP, structured logs on the console

Status: accepted

## Context

The `observability` add-on has to make a service observable in a way that
works with any backend. Spring Boot 4 ships an OpenTelemetry starter;
choices remained about which signals go where, what is filtered out, and
how the service tells an orchestrator it is alive and ready.

## Decision

- **Traces and metrics** go over OTLP/HTTP with
  `spring-boot-starter-opentelemetry` (Micrometer Observation, the
  OpenTelemetry bridge and the OTLP registry). The endpoint comes from
  one environment variable, `OTLP_ENDPOINT`, defaulting to
  `http://localhost:4318`, where the compose collector listens.
  Sampling is 100% by default and is meant to be lowered per
  environment.
- **Logs** are structured JSON on the console (Elastic Common Schema),
  with the trace and span ids from the logging context. Shipping them is
  the platform's job (the container runtime, a log agent or the
  collector). Exporting logs over OTLP would need an appender that Spring
  Boot does not manage, and two copies of every log line.
- **Noise is removed at the source.** Calls to the actuator (the probes
  run every few seconds) and the runs of the outbox relay (one a second)
  are excluded from observations, and Spring
  Security's own observations are disabled so a request is one span with
  its children, not one per filter.
- **Health** is the actuator with the liveness and readiness groups
  enabled. Only health is exposed over HTTP; with `auth`, the probes stay
  public.
- **Locally**, compose runs an OpenTelemetry collector that prints what
  it receives. Choosing a backend (Jaeger, Tempo, Prometheus, a vendor)
  is a change to the collector's configuration, not to the service.

## Consequences

- The service depends on a protocol, not a vendor.
- Tests do not export anything: Spring Boot disables tracing and metric
  export in tests unless a test asks for it.
- Running the service without a collector logs export failures; the
  collector in compose, or the export flags in the reference, avoid
  them.

## Alternatives considered

- **The OpenTelemetry Java agent.** More automatic instrumentation, but
  a second instrumentation model next to Micrometer's, attached outside
  the build.
- **Prometheus scraping for metrics.** Common and simple, but it adds a
  second protocol next to OTLP and an endpoint to secure.
- **OTLP for logs.** One pipeline for every signal, at the cost of an
  extra appender and of losing plain console logs where no collector
  runs.
