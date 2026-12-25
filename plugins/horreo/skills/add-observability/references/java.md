# Observability for Java projects

Spring Boot's OpenTelemetry starter exports traces and metrics over
OTLP/HTTP, the console log becomes structured JSON, and the actuator
serves the health probes. Versions come from
[java/versions.md](java/versions.md): declare Spring Boot managed
dependencies without a version. Package layouts are in
[java/layouts.md](java/layouts.md); the compose services are in
[java/compose.md](java/compose.md). The reasoning is in horreo's ADR 0016.

`<base package>` is `project.base-package` from the manifest,
`<base package path>` the same with `/` instead of `.`, and
`<config package>` is the package the base section gives.

## Before you start

Run the build and make sure it passes:

```bash
./mvnw -B verify
```

## 1. Dependencies

Add to the `<dependencies>` of `pom.xml`:

```xml
<dependency>
  <groupId>org.springframework.boot</groupId>
  <artifactId>spring-boot-starter-actuator</artifactId>
</dependency>
<dependency>
  <groupId>org.springframework.boot</groupId>
  <artifactId>spring-boot-starter-opentelemetry</artifactId>
</dependency>
```

And for the tests:

```xml
<dependency>
  <groupId>org.springframework.boot</groupId>
  <artifactId>spring-boot-starter-opentelemetry-test</artifactId>
  <scope>test</scope>
</dependency>
<dependency>
  <groupId>io.opentelemetry</groupId>
  <artifactId>opentelemetry-sdk-testing</artifactId>
  <scope>test</scope>
</dependency>
```

The OpenTelemetry starter brings Micrometer, the tracing bridge and the
OTLP exporters, but not the actuator, which serves the probes. The
OpenTelemetry versions come from the bill of materials Spring Boot
imports. Without `rest-api`, also add `spring-boot-starter-webmvc` (the
probes are HTTP endpoints) and `spring-boot-starter-webmvc-test` (test
scope), which has the `MockMvcTester` of section 4. The test of section 4 needs
`org.awaitility:awaitility` (test scope, managed by Spring Boot): add it
unless `pom.xml` already has it, as with the messaging add-ons. Maven
refuses a dependency declared twice.

## 2. Configuration

Add to `src/main/resources/application.yaml`, merging with what is there:

```yaml
management:
  endpoint:
    health:
      probes:
        enabled: true
  observations:
    enable:
      spring.security: false
  tracing:
    sampling:
      probability: 1.0
  opentelemetry:
    tracing:
      export:
        otlp:
          endpoint: ${OTLP_ENDPOINT:http://localhost:4318}/v1/traces
  otlp:
    metrics:
      export:
        url: ${OTLP_ENDPOINT:http://localhost:4318}/v1/metrics
logging:
  structured:
    format:
      console: ecs
```

| Setting | Why |
|---|---|
| `probes.enabled` | `/actuator/health/liveness` and `/actuator/health/readiness`, which an orchestrator polls. Spring Boot enables them only on Kubernetes otherwise |
| `observations.enable.spring.security` | Without it Spring Security records a span per filter of every request. Harmless without `auth` |
| `sampling.probability` | Every request is traced. Lower it per environment with `MANAGEMENT_TRACING_SAMPLING_PROBABILITY` |
| `OTLP_ENDPOINT` | One variable for both signals; the default is the collector of compose, published on the host |
| `console: ecs` | One JSON object per line in Elastic Common Schema; lines written during a request carry its `traceId` and `spanId` |

Only `health` is exposed over HTTP, which is Spring Boot's default; do
not add `management.endpoints.web.exposure.include`. Logs are not sent
over OTLP (ADR 0016): the platform collects the console.

Without a collector at the endpoint, the metrics exporter logs a warning
once a minute. When the application runs alone, start the collector of
compose (`docker compose up -d otel-collector`) or set
`MANAGEMENT_OTLP_METRICS_EXPORT_ENABLED=false`. Tests export nothing:
Spring Boot disables tracing and metric export in tests unless a test
asks for it with `@AutoConfigureTracing`, as the test of section 4 does;
that test turns the OTLP exporter off itself.

## 3. Keeping the probes out of the traces

Probes run every few seconds and would bury the requests that matter.
Create `ObservabilityConfiguration.java` in `<config package>`:

```java
package <config package>;

import io.micrometer.observation.ObservationPredicate;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.server.observation.ServerRequestObservationContext;

/**
 * Keeps the probes and other actuator calls out of the traces: they would bury the requests that matter.
 */
@Configuration(proxyBeanMethods = false)
class ObservabilityConfiguration {

    @Bean
    ObservationPredicate noActuatorObservations() {
        return (name, context) -> !(context instanceof ServerRequestObservationContext request
                && request.getCarrier().getRequestURI().startsWith("/actuator"));
    }
}
```

Spring also records every run of a `@Scheduled` method. The relay of the
outbox runs once a second, so with `messaging-publisher` add this bean to
the class, and "and the runs of the outbox relay" to its comment:

```java
@Bean
ObservationPredicate noOutboxObservations() {
    return (name, context) -> !(context instanceof ScheduledTaskObservationContext task
            && task.getTargetClass().getSimpleName().equals("OutboxRelay"));
}
```

`ScheduledTaskObservationContext` is in
`org.springframework.scheduling.support`. The relay loses its spans and
its metrics; the jobs of `scheduled-jobs` keep theirs.

## 4. Test

Create `src/test/java/<base package path>/ObservabilityIntegrationTest.java`:

```java
package <base package>;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import io.opentelemetry.api.trace.SpanKind;
import io.opentelemetry.sdk.testing.exporter.InMemorySpanExporter;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.micrometer.tracing.test.autoconfigure.AutoConfigureTracing;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

/**
 * The probes answer, requests are traced and the probes are not.
 */
@SpringBootTest(properties = "management.tracing.export.otlp.enabled=false")
@AutoConfigureMockMvc
@AutoConfigureTracing
@Import({TestcontainersConfiguration.class, ObservabilityIntegrationTest.Spans.class})
class ObservabilityIntegrationTest {

    @Autowired
    MockMvcTester mvc;

    @Autowired
    InMemorySpanExporter spans;

    @Test
    void healthProbesAnswer() {
        assertThat(mvc.get().uri("/actuator/health/liveness")).hasStatusOk();
        assertThat(mvc.get().uri("/actuator/health/readiness")).hasStatusOk();
    }

    @Test
    void requestsAreTracedAndProbesAreNot() {
        spans.reset();
        mvc.get().uri("/actuator/health/readiness").exchange();
        mvc.get().uri("/stock/{sku}", "MUG-1").exchange();

        await().atMost(Duration.ofSeconds(10)).untilAsserted(() -> assertThat(spans.getFinishedSpanItems())
                .filteredOn(span -> span.getKind() == SpanKind.SERVER)
                .singleElement().satisfies(span -> assertThat(span.getName()).startsWith("http get")));
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class Spans {

        @Bean
        InMemorySpanExporter spanExporter() {
            return InMemorySpanExporter.create();
        }
    }
}
```

- `@AutoConfigureTracing` turns tracing back on for this test, and the
  in-memory exporter collects what would have gone to the collector.
  Spans are exported in batches, so the test waits for them.
- `management.tracing.export.otlp.enabled=false` keeps the real OTLP
  exporter off; without it the test logs an `ERROR` for every batch it
  cannot send to `localhost:4318`. The probes are reached without a
  token, so with `auth` the first test also proves they are public.
- Call one real path of the API in the second test, or `/no-such-resource`
  if there is none yet. The answer does not matter (a 401 with `auth`, a
  404): the request is traced either way, and the probe is not.
- Without `persistence`, drop `TestcontainersConfiguration` from
  `@Import`.
- The second test looks only at the spans of the server. The rest of the
  application records its own: a client of Redis or of another HTTP
  API, a job. With `messaging-publisher`, add this after the `await()`,
  which fails without the second bean of section 3:

  ```java
  assertThat(spans.getFinishedSpanItems()).noneMatch(span -> span.getName().startsWith("task outboxRelay."));
  ```

## 5. Base `layered`

`<config package>` is `<base package>.config`. No new architecture rule:
observability is cross-cutting, and the base rules already keep
`model` free of frameworks.

## 6. Base `hexagonal`

`<config package>` is the configuration package of the manifest's
`naming` (see [java/layouts.md](java/layouts.md)). The domain and the
application ring stay free of Micrometer and OpenTelemetry; the existing
rules already enforce it. A custom span or metric, if one is ever needed,
goes in an adapter.

## 7. Base `vertical-slice`

`<config package>` is `<base package>.shared.config`; if the package is
new, give it a `package-info.java` like the other `shared` packages. No
new architecture rule.

## 8. Base `modular-monolith`

The add-on is project-wide: one application, one exporter.
`<config package>` is `<base package>.shared.config` (the open shared
module). The test goes in the base package of the test sources.

An event between modules leaves no span: the trace of the request that
publishes it has the span of the request and nothing about the event. A
method with `@ApplicationModuleListener` runs after the commit, in
another thread and outside that trace, so what it logs has no `traceId`.
A span opened inside it starts a trace of its own. This is expected.
With `spring.task.execution.propagate-context: true`, which no skill
sets, its lines and spans join the trace of the request, except for an
event published again after a restart; the event itself still has no
span.

## 9. Compose

If `compose.yaml` exists, add the collector service with its
configuration file, the application's `OTLP_ENDPOINT` entry, its
`depends_on` entry and its health check from the collector section of
[java/compose.md](java/compose.md), as one diff. An application that had
no `ports` because it served no HTTP needs them now, and `EXPOSE 8080` in
its `Dockerfile`.

In a project inside a larger repository the file is the one at the root:
write nothing, and give those lines for it as *In a repository with
several projects* of that file says, when it exists and has a service for
this project.

Otherwise write nothing and give nothing: `add-container-setup` adds the
collector when it reads the manifest.

After `docker compose up --build --wait` and one request (to
`/no-such-resource` when there is no API),
`docker compose logs otel-collector` shows a `Traces` line within a few
seconds and a `Metrics` line within a minute.

## 10. Build

```bash
./mvnw -B verify
```

Expected: the build passes with no `WARN` or `ERROR` lines that were not
there before (with Kafka, `MessagingConfigurationTest` leaves one),
`ObservabilityIntegrationTest` passes, and the test logs are JSON lines.

## Without Python

Only the manifest steps use Python; follow
[manifest.md](manifest.md) to validate and record the add-on by hand.
