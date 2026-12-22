# add-container-setup 01: services from the manifest

## Starting state

`examples/java-modular-monolith-shop` without `Dockerfile`,
`.dockerignore`, `compose.yaml` and `compose/` (`persistence`,
`rest-api`, `auth`, `observability`). Docker running, ports 8080, 8180
and 4318 free.

## Prompt

> Give me a Docker image and a way to run everything locally.

## Expected result

A multi-stage `Dockerfile`, and compose with the application,
PostgreSQL, Keycloak and the collector, derived from the manifest
without asking which services to include.

## Checklist

- [ ] `horreo.toml` is unchanged.
- [ ] `docker build .` succeeds; the runtime image runs as a non-root
      user.
- [ ] `docker compose up --build --wait` reports every service healthy or
      running.
- [ ] A token from `http://localhost:8180` is accepted by the
      application on `http://localhost:8080` (issuer and keys resolved).
- [ ] The health checks of the application and of Keycloak have
      `start_period: 3m`, and no service has a memory limit.
- [ ] `docker compose logs app` has no `WARN` or `ERROR` lines.
- [ ] `docker compose down -v` leaves nothing running.
