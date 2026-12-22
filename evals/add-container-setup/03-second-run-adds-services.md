# add-container-setup 03: a second run after a new add-on

## Starting state

A project whose `compose.yaml` was written before `observability` was
applied: it has the application, with its port, and PostgreSQL only. The
project has `rest-api`, so its `Dockerfile` has `EXPOSE`.

## Prompt

> Update the container setup.

## Expected result

The skill keeps `Dockerfile` and the existing services, and proposes
only the collector, `OTLP_ENDPOINT`, the `depends_on` entry and the
health check, as one diff.

## Checklist

- [ ] `Dockerfile` and the `postgres` service are byte-for-byte
      unchanged.
- [ ] The added blocks match the collector section of `compose.md`.
- [ ] `docker compose up --build --wait` reports `app` healthy.
