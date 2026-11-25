# Container setup for Java projects

A multi-stage `Dockerfile` that builds with the Maven wrapper and runs
the layered Spring Boot jar on a JRE, and a `compose.yaml` assembled from
[java/compose.md](java/compose.md). Image tags come from the container
images table in [java/versions.md](java/versions.md). The reasoning is in
horreo's ADRs 0013 and 0014.

## 1. Dockerfile

Create `Dockerfile` in the project root:

```dockerfile
# syntax=docker/dockerfile:1

# Build stage: compiles the application with the Maven wrapper and splits the jar into layers.
FROM eclipse-temurin:25.0.5.1_2-jdk-alpine AS build
WORKDIR /workspace
COPY mvnw pom.xml ./
COPY .mvn/ .mvn/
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
- `-DskipTests`: the tests need a container runtime for Testcontainers,
  which a `docker build` does not have. The build and the CI workflow run
  them before the image is built.
- `target/*.jar` matches one file: Spring Boot keeps the plain jar as
  `*.jar.original`.
- Both tags come from the versions table. The Alpine runtime image
  brings `wget`, which the compose health check uses.

Create `.dockerignore`:

```text
target/
.git/
.idea/
*.iml
compose.yaml
compose/
```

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
the application's `environment` and `depends_on`.

## 3. Verify

Build the image:

```bash
docker build -t <project>:local .
```

Start everything and wait for the health checks:

```bash
docker compose up --build --wait
```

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

Look at the application's log for warnings and errors:

```bash
docker compose logs app
```

Stop everything and remove the volumes:

```bash
docker compose down -v
```

## Without Python

Only the manifest is read with Python; follow [manifest.md](manifest.md)
to read the add-ons and their options by hand.
