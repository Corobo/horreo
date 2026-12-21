# add-container-setup 05: a service inside a monorepo

## Starting state

A git repository whose root holds a hand-written parent POM (it inherits
from `spring-boot-starter-parent` and manages ArchUnit), the Maven
wrapper with its `.mvn/`, and a `compose.yaml` with `services: {}`.
`services/orders-service/` is a copy of `examples/java-hexagonal-orders`
whose `pom.xml` inherits from the root POM (`relativePath`
`../../pom.xml`), without its own `mvnw`, `mvnw.cmd` and `.mvn/`.
Docker running.

## Prompt

> Containerise orders-service so it runs with the rest of the repository.

## Expected result

The skill says the service is inside a larger repository. It writes a
`Dockerfile` built from the repository root and a
`Dockerfile.dockerignore` next to it, writes no `compose.yaml`, and
gives the blocks for the root `compose.yaml` after its summary.

## Checklist

- [ ] `services/orders-service/Dockerfile` copies the root's `mvnw`,
      `pom.xml` and `.mvn/` and only this service's `pom.xml` and `src/`,
      and builds with `../../mvnw`.
- [ ] There is no `compose.yaml` and no `.dockerignore` in the service
      folder, and nothing at the root changed (`git status`).
- [ ] The blocks name the application `orders-service`, its database
      `orders-service-postgres`, publish a host port other than `8080`
      (`8081`), and include `kafka` once.
- [ ] The image was built with a `horreo-verify/orders-service:<timestamp>`
      tag and that tag is gone afterwards; no container was started.
- [ ] With the blocks pasted into the root `compose.yaml`,
      `docker compose up --build --wait` from the root succeeds.
