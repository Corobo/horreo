---
name: add-container-setup
description: Containerise an existing horreo project and run it locally with everything it needs. Use when the user wants a Dockerfile, a Docker or OCI image, a multi-stage build, docker compose or a compose.yaml, a local environment with PostgreSQL, Kafka, RabbitMQ, Keycloak or an OpenTelemetry collector, or to run the service on their machine. Writes a multi-stage Dockerfile with a layered Spring Boot jar and a non-root JRE image, and a compose.yaml whose services follow the add-ons in horreo.toml; a second run adds the services of add-ons applied since. Reads the horreo.toml manifest and never changes it.
license: Apache-2.0
metadata:
  version: "0.1.0"
---

# Add container setup

Builds an image of the service and a local environment around it: a
`Dockerfile` and a `compose.yaml` with the backing services the
manifest's add-ons need. It is a delivery skill: it reads `horreo.toml`
and never writes it (horreo's ADR 0013). The image decision is in
ADR 0014.

In a project that is one of several in a repository (a monorepo), it
writes the project's `Dockerfile` and gives, instead of a `compose.yaml`
of its own, the blocks to add to the `compose.yaml` at the repository
root (horreo's ADR 0025).

`<skill>` stands for this skill's folder; `references/…` is relative to
it. Commands run from the project root.

## When to use / when not to use

Use it when a horreo project needs an image or a way to run it locally
with its database, broker, identity provider or collector.

Do not use it when:

- There is no `horreo.toml`. Offer `scaffold-project` for a new project or
  `adopt-project` for an existing one.
- The user wants to deploy to a cluster (Kubernetes manifests, Helm). That
  is not covered; the image and the health probes are what a deployment
  would use.

## Preconditions

1. Read [references/conventions.md](references/conventions.md). It applies
   to everything this skill writes.
2. Check that Python 3.11 or newer is available (`python3 --version`). If
   it is not, read the manifest by hand as described in
   [references/manifest.md](references/manifest.md), and say so in the
   summary.
3. Validate the manifest and stop on any problem:

   ```bash
   python3 <skill>/scripts/horreo_manifest.py validate
   ```

4. List the add-ons:

   ```bash
   python3 <skill>/scripts/horreo_manifest.py addons
   ```

   and read the brokers with
   `horreo_manifest.py get addons.messaging-publisher.broker` and
   `addons.messaging-consumer.broker` when those add-ons are present.
5. Find out whether the project is inside a larger repository, as
   [references/conventions.md](references/conventions.md) says
   (*A project inside a larger repository*), and say which case applies
   when asking the inputs.
6. Look for `Dockerfile`, `.dockerignore` and `compose.yaml`. Each one
   that exists is kept: the skill only proposes what is missing from it.
   Stop when all three exist, `compose.yaml` already has a service for
   every add-on that needs one, and the port is exposed and published if
   the project now serves HTTP, and say so. It serves HTTP with
   `rest-api` or `observability`, or with a web server the manifest does
   not name; the language reference says how to look. Inside a larger
   repository, the project's files are the `Dockerfile` and its ignore
   file, and the `compose.yaml` that counts is the one at the repository
   root, which is only read: stop when both project files exist, the root
   file already has the project's services, and the same is true of the
   port.
7. Read `stack.language` with `horreo_manifest.py get`. If
   `references/<language>.md` does not exist, say the language is not
   supported by this skill yet and stop. Do not improvise.
8. Find out whether anything keeps the application running: a web server,
   a message listener, or a scheduled job, the relay of
   `messaging-publisher` included. A `modular-monolith` normally runs:
   Spring Modulith has a scheduler. The language reference says how to
   look. With none, it starts and exits with code 0, in a container too.
   Say so before writing, and ask whether to wait until there is an API, a
   consumer or a job, to write only the `Dockerfile`, or to write
   everything anyway.
9. Check that a container runtime is available (`docker info`). Without
   one the files can be written but not verified; say so before starting.

## Inputs to ask the user

Ask in one round, offering the defaults.

| Input | Default | Notes |
|---|---|---|
| Host port of the application | `8080`; inside a larger repository, the first port from `8081` up that the root `compose.yaml` does not publish | The port published by compose. Only when the project serves HTTP |
| Memory limits | none | Whether to limit the memory of the application, Kafka and Keycloak, so that several can run on one machine; the values are in *Memory limits* of [references/java/compose.md](references/java/compose.md). An existing `compose.yaml` gets them only if the user asks, as a diff |

The services come from the manifest, not from the user: list them back
before writing.

| Add-on in the manifest | Service |
|---|---|
| `persistence` | PostgreSQL |
| `messaging-publisher` or `messaging-consumer` with `broker = "kafka"` | Kafka |
| `messaging-publisher` or `messaging-consumer` with `broker = "rabbitmq"` | RabbitMQ |
| `auth` | Keycloak, with the realm of the tests |
| `observability` | OpenTelemetry collector, and the application's health check |

## Steps

Load `references/<language>.md` and follow, in order:

1. The `Dockerfile` and `.dockerignore`, unless they exist. A
   `Dockerfile` without `EXPOSE` in a project that now serves HTTP gets
   that line, as a diff. Inside a
   larger repository, the reference says which `Dockerfile` the
   project's build needs: built from the project folder, or from the
   repository root when the build reads files there.
2. `compose.yaml`: the skeleton and one service per row of the table
   above that applies, each with the application's environment and
   `depends_on` entries, from
   [references/java/compose.md](references/java/compose.md). When the
   file exists, add only the missing services, and the application's
   `ports` if the project now serves HTTP and has none. Inside a larger
   repository, write no `compose.yaml`: prepare the blocks for the root
   one, as that reference says (*In a repository with several
   projects*), leaving out what the root file already has and giving
   the lines an existing block lacks.
3. The verification run of the reference: build the image, start
   everything, call the application, stop it. Inside a larger
   repository, only the image is built.

## Safety

- Never overwrite an existing `Dockerfile` or `compose.yaml`. Show what
  to add as a diff and get confirmation.
- Inside a larger repository, never write the root `compose.yaml`, its
  `.dockerignore` or anything outside the project folder.
- Inside a larger repository, tag the image the verification builds
  with the name the reference gives, which no other project uses, and
  remove only that tag.
- Write only local development credentials; if there are any, keep the
  comment that says so at the top of `compose.yaml`.
- Do not change the application's configuration to suit compose:
  compose passes its addresses through environment variables.
- Stop what you started: leave no containers or volumes running after
  the verification.

## Verification

For a project that is the root of its repository, run the verification
of the language reference: the image builds,
`docker compose up --build --wait` reports every service healthy or
running, the application is still running and answers, and
`docker compose down -v` removes it all. `--wait` may succeed for an
application that ends a moment later: the reference says how to check it.
Report each step that could not be run and why.

Inside a larger repository the verification builds the image and
removes it; it starts nothing, so it publishes no port that another
project of the repository may be using. Say that the project runs once
the blocks are in the root `compose.yaml`, with
`docker compose up --build --wait` from the repository root.

## Finish

The manifest is unchanged: this skill only reads it.

Summarise in three to five lines: the image and how it is built, the
services in `compose.yaml`, the command to start and stop it, how to call
the application (with a token from Keycloak when `auth` is applied), that
it starts and exits at once if nothing keeps it running, and a suggested
next step, such as `add-github-actions` to build the image in CI.

Inside a larger repository, after the summary, give the blocks for the
root `compose.yaml` as one YAML listing, say that the file belongs to the
repository root and is not written by the skill, and name the services
it already had that the project reuses (the broker).
