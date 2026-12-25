# Container setup for Java projects

A multi-stage `Dockerfile` that builds with the Maven wrapper and runs
the layered Spring Boot jar on a JRE, and a `compose.yaml` assembled from
[java/compose.md](java/compose.md). Image tags come from
[java/versions.md](java/versions.md): the project's own, or the container
images table. The reasoning is in
horreo's ADRs 0013 and 0014.

Built and run with compose: a modular monolith with PostgreSQL, Keycloak
and the collector (tokens accepted, traces received); a hexagonal Kafka
publisher (events read from the topic); a hexagonal RabbitMQ consumer
with no HTTP (messages consumed, duplicates skipped). **Not built yet:**
a Kafka consumer and a RabbitMQ publisher, which use the same service
blocks.

Inside a larger repository (section 4), built: two Kafka services whose
`pom.xml` inherits from a parent POM at the repository root, one with
its own wrapper and one using the root's, each image built from the
root, run together from a root `compose.yaml` with the blocks of
section 4 (an event published by one consumed by the other); one
service with the collector in the root file (its traces and metrics
arrived); and, with blocks written by hand, two services with `auth`, neither with a local parent
(section 1 as it is, with `context: <path>`), on one Keycloak: each
accepted a token of its own realm and refused one of the other's.
**Not built yet:** RabbitMQ there.

## 1. Dockerfile

Create `Dockerfile` in the project root:

```dockerfile
# syntax=docker/dockerfile:1

# Build stage: compiles the application with the Maven wrapper and splits the jar into layers.
FROM eclipse-temurin:25.0.5.1_2-jdk-alpine AS build
WORKDIR /workspace
# Maven itself: in a layer of its own, not in the cache that simultaneous builds share.
ENV MAVEN_USER_HOME=/opt/maven
COPY mvnw ./
COPY .mvn/ .mvn/
RUN ./mvnw -B -q --version
COPY pom.xml ./
RUN --mount=type=cache,target=/root/.m2 ./mvnw -B -q dependency:go-offline
COPY src/ src/
RUN --mount=type=cache,target=/root/.m2 ./mvnw -B -q package -DskipTests \
    && java -Djarmode=tools -jar target/*.jar extract --layers --launcher --destination target/extracted

# Runtime stage: a JRE, the layers from the least to the most often changed, and a non-root user.
FROM eclipse-temurin:25.0.5.1_2-jre-alpine
RUN addgroup -S app && adduser -S app -G app
USER app
WORKDIR /app
COPY --from=build /workspace/target/extracted/dependencies/ ./
COPY --from=build /workspace/target/extracted/spring-boot-loader/ ./
COPY --from=build /workspace/target/extracted/snapshot-dependencies/ ./
COPY --from=build /workspace/target/extracted/application/ ./
EXPOSE 8080
ENTRYPOINT ["java", "org.springframework.boot.loader.launch.JarLauncher"]
```

- The dependencies are resolved in their own layer, before the sources
  are copied, so a change to the code does not download them again. The
  cache mount keeps the Maven repository between builds on the same
  machine.
- `MAVEN_USER_HOME` is where the wrapper installs Maven; the Maven
  repository stays in `/root/.m2`. Without it the wrapper installs Maven
  inside the cache mount, which every image built on the machine shares.
  While that Maven version is not in the cache yet, builds that run at
  the same time install it at once, and one may run a half-copied Maven
  and fail with exit code 127. Repeating only the installation step, on
  a busy machine and with three builds started a fraction of a second
  apart, two of them without the line, that was seen in 2 rounds of 200,
  never in a build with the line. Three whole `Dockerfile`s started
  together with an empty cache passed, in one round each with none, one
  and two of them without the line. Builds that run at the same time
  still share the Maven repository, where no failure was seen.
- An existing `Dockerfile` without `MAVEN_USER_HOME` is kept, like any
  other. If the user asks about that failure, propose as a diff, for this
  project's `Dockerfile` only, the lines from the comment above `ENV` to
  `COPY pom.xml ./`, in place of `COPY mvnw pom.xml ./` and
  `COPY .mvn/ .mvn/`. For a project with its own wrapper under a parent
  POM, use the lines section 4 gives for that case. If other projects of
  the repository have a `Dockerfile` without the line, do not change
  them: after the summary, name each file and give the lines it needs,
  because two without it can still fail next to one that has it.
- `-DskipTests`: the tests need a container runtime for Testcontainers,
  which a `docker build` does not have. The build and the CI workflow run
  them before the image is built.
- `target/*.jar` matches one file: Spring Boot keeps the plain jar as
  `*.jar.original`.
- `EXPOSE` only when the application serves HTTP: with `rest-api`,
  `observability`, or a web starter in `pom.xml`
  (`spring-boot-starter-webmvc`, `-web` or `-webflux`), which an adopted
  project may have without either add-on. Otherwise leave the line out.
  If the project serves HTTP later, a second run of this skill adds
  `EXPOSE 8080` before `ENTRYPOINT`, and the `ports` of the application
  in `compose.yaml`.
- Both tags come from the versions table. The Alpine runtime image
  brings `wget`, which the compose health check uses.

Create `.dockerignore`:

```text
target/
.git/
.github/
.idea/
*.iml
compose.yaml
compose/
```

Inside a larger repository, use section 4 to choose the `Dockerfile`.

## 2. compose.yaml

Write the skeleton of [java/compose.md](java/compose.md) and, for each
service the manifest asks for, its block and the application's entries,
in this order: PostgreSQL, the broker (once, even if both messaging
add-ons use it), Keycloak, the collector. Each section of that reference
says which configuration files go in `compose/`.

The application's configuration already reads everything compose passes:
Spring Boot maps `SPRING_DATASOURCE_URL` to `spring.datasource.url` and
so on, and the `auth` and `observability` add-ons read `AUTH_ISSUER_URI`
and `OTLP_ENDPOINT`.

When `compose.yaml` exists, read it, list the services of the table in
`SKILL.md` that are missing, and add only those, with their entries in
the application's `environment` and `depends_on`. If the application now
serves HTTP and has no `ports`, add them too, with the `EXPOSE` of
section 1, in the same diff.

Inside a larger repository, write no `compose.yaml`: section 4 says
what to give instead.

**An application that ends.** The JVM exits when the application has
started and no thread keeps it alive. A web server does, and so do a
listener (`@KafkaListener`, `@RabbitListener`) and a `@Scheduled` method
with `@EnableScheduling`; a database connection does not. A
`modular-monolith` with `spring-modulith-starter-core` does not end
either: its Moments module has a scheduler, unless
`spring.modulith.moments.enabled` is `false`. When the application
serves no HTTP (section 1), search `src/main/java` for those annotations. With none of them the container
ends with code 0 as soon as it starts: say so, and write the files the
user still wants. Do not add anything to the project, or a restart policy
to compose, to keep it alive.

## 3. Verify

Inside a larger repository, verify as section 4 says instead.

Build the image and start everything, waiting for the health checks:

```bash
docker compose up --build --wait
```

Without `observability` the application has no health check, so
`--wait` returns as soon as its container runs, before Spring Boot has
started. Wait for the startup line first, or for the container to end:

```bash
until docker compose logs app | grep -qE "Started [A-Za-z0-9_]+ in " \
  || [ "$(docker compose ps -a app --format '{{.State}}')" = "exited" ]; do sleep 2; done
```

Then check that it is still running, a few seconds later because an
application with nothing to do takes a moment to end:

```bash
sleep 5; docker compose ps -a app --format '{{.State}} {{.ExitCode}}'
```

`running 0` is right. `exited 0` means that nothing keeps it running
(section 2), and any other code that it failed: read its log. `--wait`
tells neither: it answers 0 if the container was up when compose looked,
and fails with `exited (0)` if it had already ended.

Call the application once. With `observability` the probe answers
without a token:

```bash
curl -s http://localhost:8080/actuator/health/readiness
```

Without it, call one operation of the API. With `auth`, get a token
first with the command in the Keycloak section of
[java/compose.md](java/compose.md) and send it as
`Authorization: Bearer <token>`. With `observability`, check that the
collector received the request (`docker compose logs otel-collector`,
a `Traces` line).

With a messaging add-on, exercise the broker too:

- **Publisher, Kafka.** Trigger the event through the API and read the
  topic from inside the broker:

  ```bash
  docker compose exec -T kafka /opt/kafka/bin/kafka-console-consumer.sh --bootstrap-server localhost:9092 --topic <topic> --from-beginning --timeout-ms 10000
  ```

- **Consumer, RabbitMQ.** Check that the application's queues have a
  consumer:

  ```bash
  docker compose exec -T rabbitmq rabbitmqctl list_consumers -q
  ```

  To deliver a test message, the image has no management tools; enable
  the plugin in the running container
  (`rabbitmq-plugins enable rabbitmq_management`, gone with `down -v`) and
  publish an envelope to the exchange through its HTTP API with the
  container's `wget`.
- **Consumer, Kafka.** Produce an envelope with
  `/opt/kafka/bin/kafka-console-producer.sh` inside the `kafka`
  container.

A service without HTTP (section 1) is verified
this way only.

Look at the application's log for warnings and errors:

```bash
docker compose logs app
```

Stop everything and remove the volumes:

```bash
docker compose down -v
```

## 4. Inside a larger repository

The project is one of several in its git repository (*A project inside
a larger repository* in [conventions.md](conventions.md)). `<path>` is
the project folder relative to the repository root
(`git rev-parse --show-prefix` in the project root, without the
trailing `/`), and `<up>` the way back from it (`../..` for
`services/orders-service`).

**Which `Dockerfile`.** Read the `<parent>` of `pom.xml`:

- `spring-boot-starter-parent`, and the project has its own `mvnw` and
  `.mvn/`: the build needs nothing outside the project folder. Write
  section 1 as it is; the context is the project folder.
- A parent POM in the repository (*Inside a larger repository* in
  [java/versions.md](java/versions.md)): Maven needs it to build, so
  the context is the repository root. Write `Dockerfile` in the project
  folder:

  ```dockerfile
  # syntax=docker/dockerfile:1
  # Built from the repository root, where the parent POM is:
  #   docker build -f <path>/Dockerfile .

  # Build stage: compiles the application with the repository's Maven wrapper and splits the jar into layers.
  FROM eclipse-temurin:25.0.5.1_2-jdk-alpine AS build
  WORKDIR /workspace
  # Maven itself: in a layer of its own, not in the cache that simultaneous builds share.
  ENV MAVEN_USER_HOME=/opt/maven
  COPY mvnw ./
  COPY .mvn/ .mvn/
  RUN ./mvnw -B -q --version
  COPY pom.xml ./
  COPY <path>/pom.xml <path>/
  WORKDIR /workspace/<path>
  RUN --mount=type=cache,target=/root/.m2 <up>/mvnw -B -q dependency:go-offline
  COPY <path>/src/ src/
  RUN --mount=type=cache,target=/root/.m2 <up>/mvnw -B -q package -DskipTests \
      && java -Djarmode=tools -jar target/*.jar extract --layers --launcher --destination target/extracted

  # Runtime stage: a JRE, the layers from the least to the most often changed, and a non-root user.
  FROM eclipse-temurin:25.0.5.1_2-jre-alpine
  RUN addgroup -S app && adduser -S app -G app
  USER app
  WORKDIR /app
  COPY --from=build /workspace/<path>/target/extracted/dependencies/ ./
  COPY --from=build /workspace/<path>/target/extracted/spring-boot-loader/ ./
  COPY --from=build /workspace/<path>/target/extracted/snapshot-dependencies/ ./
  COPY --from=build /workspace/<path>/target/extracted/application/ ./
  EXPOSE 8080
  ENTRYPOINT ["java", "org.springframework.boot.loader.launch.JarLauncher"]
  ```

  - `EXPOSE` as in section 1: only when the project serves HTTP.
  - It copies the root's wrapper, `pom.xml` and `.mvn/`, and only this
    project's `pom.xml` and `src/`: a change in another project does
    not rebuild this image; a change in the parent POM does.
  - If the project has its own `mvnw` and `.mvn/`, the build uses
    them: copy the project's `mvnw` and `.mvn/` into `<path>/` instead
    of the root's into `./`, install Maven with
    `RUN <path>/mvnw -B -q --version`, and run `./mvnw` instead of
    `<up>/mvnw`. From the root, copy only `pom.xml`.
  - With the parent elsewhere than the repository root, copy each local
    parent POM to its own path before the project's.

  Instead of `.dockerignore`, write `Dockerfile.dockerignore` next to it,
  in the project folder. Docker reads the ignore file of the context's
  root, which is the repository's; a `<Dockerfile>.dockerignore` next to
  the `Dockerfile` replaces it for this build, so the project's own
  folder is enough. Its paths are relative to the repository root:

  ```text
  **/target/
  .git/
  **/.github/
  **/.idea/
  **/*.iml
  **/compose.yaml
  **/compose/
  ```

**The root `compose.yaml`.** Do not write one in the project. Read the
repository root's `compose.yaml` if there is one, and prepare the blocks
it is missing, following *In a repository with several projects* in
[java/compose.md](java/compose.md): the application as `<project>`, its
database as `<project>-postgres`, the broker, Keycloak and the collector
once. If the root file
already has the application's block and it lacks something the project
now needs (`ports` when it serves HTTP, the entries of a new add-on),
give those lines and say which service they go in. For a Kafka project
whose `Dockerfile` is built from the root:

```yaml
  <project>:
    build:
      context: .
      dockerfile: <path>/Dockerfile
    ports:
      - "<host port>:8080"
    environment:
      SPRING_DATASOURCE_URL: jdbc:postgresql://<project>-postgres:5432/<db>
      SPRING_DATASOURCE_USERNAME: <db>
      SPRING_DATASOURCE_PASSWORD: <db>
      SPRING_KAFKA_BOOTSTRAP_SERVERS: kafka:9092
    depends_on:
      <project>-postgres:
        condition: service_healthy
      kafka:
        condition: service_healthy

  <project>-postgres:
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

and the `kafka` block of [java/compose.md](java/compose.md), only if the
root file does not have it. Both images carry the project's tags (*A
project's own versions* in [java/versions.md](java/versions.md)). When the application serves no
HTTP (section 1), leave `ports` out. If nothing keeps it running (*An
application that ends* in section 2), say so with the blocks, and that
the application's one is better added when it has an API, a consumer or a
job: until then `docker compose up --wait` may report success although
its container ends.

**Verify.** Build the image only; start nothing, so no port is taken
from another project that may be running. Tag it with a name of its own
and a timestamp, so it cannot replace an image of another project on the
same machine, and remove exactly that tag afterwards. From the
repository root when the context is the root:

```bash
tag="horreo-verify/<project>:$(date +%Y%m%d%H%M%S)"
docker build -f <path>/Dockerfile -t "$tag" .
docker image rm "$tag"
```

From the project folder when the context is the project folder:
`docker build -t "$tag" .` with the same `tag` and removal.

Then give the blocks after the summary, and say that the project runs
with the others once they are in the root `compose.yaml`:
`docker compose up --build --wait` from the repository root. Without
`observability` the application has no health check, so the command may
return before it has started, or after it has ended:
`docker compose ps -a <project>` and `docker compose logs <project>` tell.

## Without Python

Only the manifest is read with Python; follow [manifest.md](manifest.md)
to read the add-ons and their options by hand.
