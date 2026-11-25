# add-observability 02: after auth, with compose present

## Starting state

A project with `rest-api`, `persistence` and `auth`, and a
`compose.yaml` written by `add-container-setup` (PostgreSQL and
Keycloak). Docker running.

## Prompt

> Make the service observable.

## Expected result

The probes answer without a token (the `auth` filter chain already
permits them), and compose gains the collector, `OTLP_ENDPOINT` and the
application's health check in one diff.

## Checklist

- [ ] `healthProbesAnswerWithoutAToken` passes without any change to
      `SecurityConfiguration`.
- [ ] `compose/otel-collector.yaml` exists and `compose.yaml` has the
      `otel-collector` service and the `app` health check.
- [ ] `docker compose up --build --wait` reports `app` healthy, and after
      one request `docker compose logs otel-collector` shows a `Traces`
      line.
- [ ] `docker compose down -v` leaves nothing running.
