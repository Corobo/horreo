# Add-on `observability`

Traces and metrics exported with OpenTelemetry over OTLP to a
collector, structured logs on the console carrying the trace and span
ids, and health probes for liveness and readiness
([ADR 0016](../../adr/0016-what-observability-instruments.md)).

```mermaid
flowchart LR
    subgraph service["Service"]
        app["HTTP requests and other<br/>Spring observations"]
        logs["Console logs<br/>ECS JSON + traceId"]
        probes["/actuator/health<br/>liveness, readiness"]
    end
    collector["OpenTelemetry<br/>collector"]
    backend[("Tracing and<br/>metrics backend")]
    platform(["Docker or Kubernetes"])
    app -- "traces + metrics<br/>OTLP/HTTP" --> collector --> backend
    platform -- probes --> probes
```

- No instrumentation code in the business packages: Spring Boot's
  OpenTelemetry starter and the Actuator do it.
- Requests to `/actuator` and the runs of the outbox relay are left out
  of the traces, so they do not flood them.
- Logs stay on the console for the platform to collect; they are not
  exported over OTLP.
- A test checks that a request produces a span, with an in-memory
  exporter.

## Where it lives

Configuration in `application.yaml` and an `ObservabilityConfiguration`
in the configuration package of the base (`shared.config` in a modular
monolith). It is the same on every base.

## More

- Skill: [add-observability](../../../plugins/horreo/skills/add-observability)
- Local collector: [add-container-setup](../../../plugins/horreo/skills/add-container-setup)
- Example: [java-modular-monolith-shop](../../../examples/java-modular-monolith-shop)
