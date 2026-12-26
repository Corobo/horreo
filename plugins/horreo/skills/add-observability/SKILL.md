---
name: add-observability
description: Make an existing horreo service observable. Use when the user wants OpenTelemetry, distributed tracing, traces and spans, metrics, OTLP export to a collector, Micrometer, structured JSON logs with trace ids, Spring Boot Actuator, or health checks with liveness and readiness probes for Kubernetes or Docker. Adds the OpenTelemetry starter with traces and metrics over OTLP, structured console logs, the health probes, filters the probes out of the traces, adds a collector to compose and tests that requests are traced. Requires a horreo.toml manifest.
license: Apache-2.0
metadata:
  version: "0.1.0"
---

# Add observability

Makes a service observable with open standards: traces and metrics leave
over OTLP to any OpenTelemetry collector, logs are structured JSON on the
console with the trace id of each request, and the actuator answers the
liveness and readiness probes. Records the `observability` add-on in
`horreo.toml`. The decisions are in horreo's ADR 0016.

`<skill>` stands for this skill's folder; `references/…` is relative to
it. Commands run from the project root.

## When to use / when not to use

Use it when a horreo service needs to be traced, measured and
health-checked.

Do not use it when:

- There is no `horreo.toml`. Offer `scaffold-project` for a new project or
  `adopt-project` for an existing one.
- The user wants a dashboard or a specific backend (Grafana, Jaeger, a
  vendor). This skill stops at the collector; choosing a backend is a
  change to the collector's configuration, which the summary points to.

## Preconditions

1. Read [references/conventions.md](references/conventions.md). It applies
   to everything this skill writes.
2. Check that Python 3.11 or newer is available (`python3 --version`). If
   it is not, do every manifest step by hand as described in
   [references/manifest.md](references/manifest.md), and say so in the
   summary.
3. Validate the manifest and stop on any problem:

   ```bash
   python3 <skill>/scripts/horreo_manifest.py validate
   ```

4. Stop if the add-on is already applied, and say so:

   ```bash
   python3 <skill>/scripts/horreo_manifest.py has-addon observability
   ```

   Exit code 0 means it is applied. The add-on is project-wide, also on a
   modular base: there is one application to observe.
5. Note whether `rest-api`, `persistence`, `auth` and
   `messaging-publisher` are applied (`has-addon`), and whether
   `compose.yaml` exists (at the root, in a project inside a larger
   repository). The reference says
   what changes with each.
6. Read `stack.language` and `architecture.base` with
   `horreo_manifest.py get`. If `references/<language>.md` does not exist,
   say the language is not supported by this skill yet and stop. If that
   reference has no section for the base, say the base is not supported
   yet and stop. Do not improvise.
7. The build must pass before anything changes, so that a failure later
   can be attributed to this skill. Run it as the language reference says.

## Inputs to ask the user

Ask in one round, offering the defaults.

| Input | Default | Notes |
|---|---|---|
| OTLP endpoint | `http://localhost:4318` | Where traces and metrics go when `OTLP_ENDPOINT` is not set; the compose collector listens there |
| Sampling | `1.0` | The share of requests traced; lower it in busy environments |

## Steps

Load `references/<language>.md` and follow, in order:

1. Its common steps: dependencies, configuration (probes, export,
   sampling, structured logs) and the filter that keeps the probes, and
   the relay of the outbox, out of the traces.
2. The section for the manifest's base: where that filter lives.
3. The test that the probes answer and that a request is traced while a
   probe is not.
4. Compose: if `compose.yaml` exists, add the collector and the
   application's health check from
   [references/java/compose.md](references/java/compose.md). A root
   `compose.yaml` of several projects is never written: give the blocks
   for it. If there is none, or it has no service for this project, write
   nothing and name `add-container-setup` in the summary.

## Safety

- Create new files freely. Before changing an existing file (the build
  file, the configuration, compose), show the diff and get confirmation.
- Expose only the `health` endpoint over HTTP. Other actuator endpoints
  reveal configuration and internals; exposing them is the user's
  decision, behind authentication.
- Never log tokens, passwords or personal data to make a trace easier to
  read.

## Verification

Run the full build as the language reference describes. The work is
finished only when the build passes with no new warnings, including the
probes and tracing test. If compose was updated, run it and check that
the collector receives traces (the reference says how); if no container
runtime is available, say that this was not checked.

## Finish

Record the add-on:

```bash
python3 <skill>/scripts/horreo_manifest.py add-addon observability
```

Summarise in three to five lines: what is exported and where
(`OTLP_ENDPOINT`), the probe URLs, the log format, whether compose was
updated or `add-container-setup` is the next step, and that the
collector's exporter is where a backend is plugged in.
