# 0014. The container image is built from a multi-stage Dockerfile

Status: accepted

## Context

`add-container-setup` has to produce an image of the service. Spring Boot
offers two ways:

- **Cloud Native Buildpacks** through `./mvnw spring-boot:build-image`:
  no file to maintain, a well-tuned JVM, layers and SBOM out of the box.
- **A `Dockerfile`** that builds the jar and copies the layers Spring
  Boot extracts from it into a JRE image.

## Decision

**A multi-stage `Dockerfile`.** The build stage compiles with the Maven
wrapper on a JDK image, using a BuildKit cache mount for the local
repository, and extracts the jar with
`java -Djarmode=tools -jar app.jar extract --layers --launcher`. The
runtime stage is a JRE image that copies the layers from the least to the
most often changed (dependencies, loader, snapshot dependencies,
application), runs as a non-root user and starts with `JarLauncher`.
Both base images are pinned in the versions table.

The tests are not run inside the image build: they need a container
runtime for Testcontainers, and the CI workflow runs them before building
the image.

## Consequences

- Every line that ends up in the image is visible and reviewable in the
  repository, which suits a project that is meant to be read.
- The same file builds the image locally, in compose and in CI, with any
  tool that understands a `Dockerfile` (`docker build`,
  `docker/build-push-action`, Podman).
- The project now owns the base image choice. Dependabot's `docker`
  ecosystem, or the versions table, keeps it current.

## Alternatives considered

- **Buildpacks.** Less to maintain, but the builder images are large,
  the first build downloads them, and what goes into the image is hidden
  behind the builder. They need a Docker daemon inside the Maven build,
  which complicates CI caching. A user who prefers them can replace the
  `Dockerfile` with `spring-boot:build-image`; compose only needs an
  image name.
- **Jib.** Builds without a daemon, but adds a plugin and its own
  configuration for something a short `Dockerfile` already covers.
