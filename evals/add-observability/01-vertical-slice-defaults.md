# add-observability 01: vertical slice with the defaults

## Starting state

`examples/java-vertical-slice-inventory` (`vertical-slice` with
`persistence`, `rest-api` and a Kafka `messaging-consumer`). Docker
running.

## Prompt

> Add OpenTelemetry tracing, metrics, JSON logs and health probes.

## Expected result

The starter and the actuator in the build, the configuration of the
reference, `ObservabilityConfiguration` in `shared.config`, and the
observability test.

## Checklist

- [ ] `horreo_manifest.py has-addon observability` exits 0.
- [ ] `application.yaml` enables the probes, sets `OTLP_ENDPOINT` for
      traces and metrics, and `logging.structured.format.console: ecs`.
- [ ] Only `health` is exposed over HTTP.
- [ ] `ObservabilityIntegrationTest` passes; removing
      `ObservabilityConfiguration` makes `requestsAreTracedAndProbesAreNot`
      fail.
- [ ] `./mvnw -B verify` passes with no warnings, and test logs are JSON
      lines.
