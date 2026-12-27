<!-- synced from shared/references/java/compose.md; do not edit -->
# Local environment with Docker Compose

How a Java project runs on one machine with everything it needs:
`compose.yaml` in the project root, configuration files for the services
in `compose/`, and the image built from the project's `Dockerfile`. One
section per backing service; each skill that adds a service writes the
block from here, so every project gets the same one. The reasoning is in
horreo's ADR 0013.

Images come from the container images table in
[versions.md](versions.md), and their tags too unless the project has
others (*A project's own versions*, in the same file).

Every password in these listings is a local development value. Say so in
a comment at the top of `compose.yaml`, and never copy them to a shared
environment.

## Names

| Placeholder | Value |
|---|---|
| `<project>` | `project.name` from the manifest |
| `<db>` | `project.name` with `-` replaced by `_` |
| `<realm>` | `project.name` |

## Skeleton

```yaml
# Runs the service with everything it needs on one machine:
#   docker compose up --build --wait
# Every password in this file is a local development value. Never reuse it.
name: <project>

services:
  app:
    build: .
    ports:
      - "8080:8080"
    environment: {}
    depends_on: {}
```

When the first `environment` or `depends_on` entry is added, replace the
`{}` with the entries; if a key ends with none, leave it out. Without
`rest-api`, `observability` or another web starter in `pom.xml` the
application serves no HTTP: leave the `ports` entry out. Without a
listener or a scheduled job either, nothing keeps it running and its
container ends as soon as it starts (except a `modular-monolith`).

Only the application, Keycloak (for tokens) and the collector (for an
application run outside compose) publish ports to the host. Databases
and brokers are reached by service name inside the compose network; the
tests use their own containers.

Adding a service to an existing `compose.yaml` means three edits: the
service block, the application's `environment` entries and its
`depends_on` entry. Show them as one diff.

If the project calls other services (entries under `clients` in
`application.yaml`), add the variable of each address, such as
`LOYALTY_URL`, to the application's `environment`: the default is
`localhost`, which inside a container is the container itself. Ask for
the address; if the other service is in the same file, it is its name
and the port inside its container (`http://loyalty-service:8080`).

## PostgreSQL (`persistence`)

```yaml
  postgres:
    image: postgres:18.7-alpine
    environment:
      POSTGRES_DB: <db>
      POSTGRES_USER: <db>
      POSTGRES_PASSWORD: <db>
    healthcheck:
      test: ["CMD-SHELL", "pg_isready -U <db> -d <db>"]
      interval: 2s
      timeout: 3s
      retries: 30
```

Application:

```yaml
    environment:
      SPRING_DATASOURCE_URL: jdbc:postgresql://postgres:5432/<db>
      SPRING_DATASOURCE_USERNAME: <db>
      SPRING_DATASOURCE_PASSWORD: <db>
    depends_on:
      postgres:
        condition: service_healthy
```

## Kafka (messaging add-ons with `broker = "kafka"`)

A single node in KRaft mode, advertised by its service name.

```yaml
  kafka:
    image: apache/kafka:4.4.0
    environment:
      KAFKA_NODE_ID: 1
      KAFKA_PROCESS_ROLES: broker,controller
      KAFKA_LISTENERS: PLAINTEXT://:9092,CONTROLLER://:9093
      KAFKA_ADVERTISED_LISTENERS: PLAINTEXT://kafka:9092
      KAFKA_LISTENER_SECURITY_PROTOCOL_MAP: CONTROLLER:PLAINTEXT,PLAINTEXT:PLAINTEXT
      KAFKA_CONTROLLER_LISTENER_NAMES: CONTROLLER
      KAFKA_CONTROLLER_QUORUM_VOTERS: 1@localhost:9093
      KAFKA_OFFSETS_TOPIC_REPLICATION_FACTOR: 1
      KAFKA_TRANSACTION_STATE_LOG_REPLICATION_FACTOR: 1
      KAFKA_TRANSACTION_STATE_LOG_MIN_ISR: 1
      KAFKA_GROUP_INITIAL_REBALANCE_DELAY_MS: 0
    healthcheck:
      test: ["CMD-SHELL", "/opt/kafka/bin/kafka-broker-api-versions.sh --bootstrap-server localhost:9092 > /dev/null"]
      interval: 5s
      timeout: 10s
      retries: 30
```

Application:

```yaml
    environment:
      SPRING_KAFKA_BOOTSTRAP_SERVERS: kafka:9092
    depends_on:
      kafka:
        condition: service_healthy
```

## RabbitMQ (messaging add-ons with `broker = "rabbitmq"`)

The `guest` user only accepts connections from the broker's own host, so
compose creates another one.

```yaml
  rabbitmq:
    image: rabbitmq:4.4.1-alpine
    environment:
      RABBITMQ_DEFAULT_USER: <db>
      RABBITMQ_DEFAULT_PASS: <db>
    healthcheck:
      test: ["CMD", "rabbitmq-diagnostics", "-q", "ping"]
      interval: 5s
      timeout: 10s
      retries: 30
```

Application:

```yaml
    environment:
      SPRING_RABBITMQ_HOST: rabbitmq
      SPRING_RABBITMQ_USERNAME: <db>
      SPRING_RABBITMQ_PASSWORD: <db>
    depends_on:
      rabbitmq:
        condition: service_healthy
```

## Keycloak (`auth`)

Imports the realm the tests use, from `src/test/resources/keycloak/`.
`KC_HOSTNAME` fixes the issuer of every token to the address the host
sees, so a token obtained with `curl` on the host is accepted by the
application inside the network; the application fetches the signing keys
through the service name.

```yaml
  keycloak:
    image: quay.io/keycloak/keycloak:26.8.2
    command: ["start-dev", "--import-realm"]
    ports:
      - "8180:8080"
    environment:
      KC_BOOTSTRAP_ADMIN_USERNAME: admin
      KC_BOOTSTRAP_ADMIN_PASSWORD: admin
      KC_HOSTNAME: http://localhost:8180
      KC_HOSTNAME_BACKCHANNEL_DYNAMIC: "true"
      KC_HEALTH_ENABLED: "true"
    volumes:
      - ./src/test/resources/keycloak:/opt/keycloak/data/import:ro
    healthcheck:
      test: ["CMD-SHELL", "exec 3<>/dev/tcp/127.0.0.1/9000 && printf 'GET /health/ready HTTP/1.1\\r\\nHost: localhost\\r\\nConnection: close\\r\\n\\r\\n' >&3 && cat <&3 | grep -q '\"status\": \"UP\"'"]
      interval: 5s
      timeout: 3s
      retries: 30
      start_period: 3m
```

The image has neither `curl` nor `wget`; the health check talks HTTP
through bash. The failures of the first `start_period` do not count: a
container is healthy at its first good answer, so a fast start is not
slowed down, and Keycloak or an application that shares two cores with
other services that start gets more than the 150 s of the `retries`. The
databases and the brokers do not need it. In return, a container that
stays up and never answers is reported three minutes later.

Application:

```yaml
    environment:
      AUTH_ISSUER_URI: http://localhost:8180/realms/<realm>
      SPRING_SECURITY_OAUTH2_RESOURCESERVER_JWT_JWK_SET_URI: http://keycloak:8080/realms/<realm>/protocol/openid-connect/certs
    depends_on:
      keycloak:
        condition: service_healthy
```

A token for a user of the realm, from the host:

```bash
curl -s http://localhost:8180/realms/<realm>/protocol/openid-connect/token -d grant_type=password -d client_id=<realm>-cli -d username=<user> -d password=<password>
```

## OpenTelemetry collector (`observability`)

Receives traces and metrics and prints a line for each batch. Create
`compose/otel-collector.yaml`:

```yaml
# Receives traces and metrics over OTLP/HTTP and prints a summary of each batch.
# Replace the debug exporter with the backend you use (Jaeger, Tempo, Prometheus, a vendor).
receivers:
  otlp:
    protocols:
      http:
        endpoint: 0.0.0.0:4318

exporters:
  debug:
    verbosity: basic

service:
  pipelines:
    traces:
      receivers: [otlp]
      exporters: [debug]
    metrics:
      receivers: [otlp]
      exporters: [debug]
```

```yaml
  otel-collector:
    image: otel/opentelemetry-collector-contrib:0.166.0
    command: ["--config=/etc/otelcol/config.yaml"]
    volumes:
      - ./compose/otel-collector.yaml:/etc/otelcol/config.yaml:ro
    ports:
      - "4318:4318"
```

Application, with its health check, which needs the readiness probe of
the same add-on:

```yaml
    environment:
      OTLP_ENDPOINT: http://otel-collector:4318
    depends_on:
      otel-collector:
        condition: service_started
    healthcheck:
      test: ["CMD", "wget", "-q", "-O", "/dev/null", "http://localhost:8080/actuator/health/readiness"]
      interval: 5s
      timeout: 3s
      retries: 30
      start_period: 3m
```

`wget` comes with the Alpine runtime image of the `Dockerfile`. Without
`observability` the application has no health check, and
`docker compose up --wait` waits only until its container is running.

`docker compose logs otel-collector` shows the batches arriving: traces
a few seconds after a request, metrics once a minute.

## Memory limits (only if the user wants them)

By default no block has a limit, and each JVM may take a quarter of the
memory of Docker's machine as heap: too much when several run together.
With limits, these entries go in the blocks above:

```yaml
  app:
    mem_limit: 768m
    environment:
      JAVA_TOOL_OPTIONS: -XX:MaxRAMPercentage=50

  kafka:
    mem_limit: 1g
    environment:
      KAFKA_HEAP_OPTS: -Xmx512m

  keycloak:
    mem_limit: 1g
```

- The percentage is of the container's limit. Half is what fits: measured
  under load, an application takes up to 250 MB outside the heap. With
  the whole heap in use that made 634 MiB of the 768; with 75 % the JVM
  counted 787, more than the limit.
- The limits do not add memory: if all of them together are more than
  Docker's machine has, one may be killed below its own limit. In both
  cases `docker inspect` says `OOMKilled`.
- An application that needs more gets a higher `mem_limit`; the
  percentage stays. If the block already has `JAVA_TOOL_OPTIONS`, add the
  option to it.
- The percentage goes here and not in the `Dockerfile`: the image also
  runs where the memory is another.
- Kafka's own heap is 1 GB, which does not fit in its limit. Keycloak
  already takes its heap from the limit (70 % of it); that was not
  measured with the heap full.
- PostgreSQL, RabbitMQ and the collector get none: they are not JVMs.

## In a repository with several projects

When the project is one of several in a repository (*A project inside a
larger repository* in [conventions.md](../conventions.md)), there is no
`compose.yaml` in the project folder: one `compose.yaml` at the
repository root runs every project together, on one network, with one
broker. Nobody but its owner writes that file; a skill gives the blocks
to add to it. The blocks are the ones above, with these names:

| Placeholder | Value |
|---|---|
| `<project>` | `project.name`: the name of the application's service |
| `<path>` | The project folder relative to the repository root (`git rev-parse --show-prefix`, without the trailing `/`) |
| `<db>` | As above: `project.name` with `-` replaced by `_` |

- **The application** is the service `<project>`, not `app`, and
  `build` points at its `Dockerfile` with the context that `Dockerfile`
  expects: `context: <path>` when it is built from the project folder,
  or `context: .` and `dockerfile: <path>/Dockerfile` when it is built
  from the repository root.
- **Its host port** is not `8080`, which every project uses inside its
  container: default to the first port from `8081` up that the root
  `compose.yaml` does not publish yet, and ask.
- **PostgreSQL** is one service per project, `<project>-postgres`, with
  the database `<db>`; the application's `SPRING_DATASOURCE_URL` names
  that service: `jdbc:postgresql://<project>-postgres:5432/<db>`.
- **The broker** is shared: `kafka` once for the repository. If the root
  `compose.yaml` already has it, give only the application's entries.
- **The collector** is shared: once for the repository, with the block
  above and its configuration in `compose/otel-collector.yaml` at the
  root, or in the folder the root already uses for such files. If the
  root `compose.yaml` already has it, give only the application's
  entries.
- **Keycloak** is shared: once for the repository, with one realm for
  each project. The block is the one above, except for `volumes`, which
  mounts the realm file of each project and not a folder: two folders
  cannot be mounted on the same path. The files do not clash, because
  each one has the name of its project:

  ```yaml
      volumes:
        - ./<path>/src/test/resources/keycloak/<project>-realm.json:/opt/keycloak/data/import/<project>-realm.json:ro
  ```

  If the root `compose.yaml` already has it, give that line and the
  application's entries. A token of one realm is refused by the
  applications of the others. To start using a realm file that changed,
  recreate the container:
  `docker compose up -d --force-recreate --wait keycloak`.
- **One realm for several services**, for a client that calls them with
  the same token, is set up by hand: `add-auth` writes one realm for each
  project. With `<shared>` as the name of that realm, these change:
  - **The realm:** the name of the file, `<shared>-realm.json`, and its
    `realm` field; in each project, the default of `issuer-uri` in
    `application.yaml` and `REALM` in `KeycloakTestConfiguration`; in
    `compose.yaml`, the two addresses with `/realms/` of each
    application. The file is mounted once, not once for each project.
  - **The client:** `AccessTokens` asks for `REALM + "-cli"`, so its
    `clientId` is `<shared>-cli`, also in `scopeMappings`.
  - **The roles and the users:** those of every service, the roles in
    `scopeMappings` too. The tests ask `AccessTokens` for a user by name,
    and the password is the username.
  - **The audience:** each service keeps its own. The client has one
    *Audience* mapper for each service, each with another `name`:
    Keycloak does not start with two equal ones. A service without its
    mapper answers `401` to every token of the realm.

  The tests of each project import a copy of that same file, not a realm
  of their own: then the test with real tokens fails when the audience of
  the service is missing. The file, `REALM`, the client and the mappers
  of two services were tried in the tests of one service: they passed,
  and without its own mapper the real tokens got a `401`. Those tests do
  not read the default of `issuer-uri`, and nothing of this was run in
  compose.
- **Not built yet:** a shared RabbitMQ. Say so when the manifest needs
  it.
- Without a root `compose.yaml`, give the whole file: the comment of the
  skeleton, saying "Runs the services of this repository" and with the
  line about passwords only if a block has one, `name:` with the
  repository folder's name, and the blocks.
  If the root file has `services: {}`, the blocks replace the `{}`.
- Paths in the blocks are relative to the repository root; a mounted
  folder of the project starts with `./<path>/`.

Each project's services start in the order of their `depends_on`;
nothing makes one project wait for another. A Kafka consumer that
starts before the publisher has created its topic logs an
`UNKNOWN_TOPIC_OR_PARTITION` warning, and may be assigned only part of
the topic's partitions until its next metadata refresh (five minutes by
default): an event on another partition arrives late, not lost. This
is reproducible with two projects: in two separate runs of 6 events,
4 were consumed at once and the other 2 exactly five minutes later;
none was lost. Restarting the consumer once the publisher has
started should avoid the wait; that was not tried.

## Run it

```bash
docker compose up --build --wait
```

```bash
docker compose down -v
```

`--wait` returns when every service with a health check is healthy and
the others have started. One of those may end a moment later, and
`--wait` has already answered 0; `docker compose ps -a` shows it. `-v`
removes the volumes, so the next start has an empty database.
