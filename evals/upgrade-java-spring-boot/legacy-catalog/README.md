# legacy-catalog

Starting state for the `upgrade-java-spring-boot` evals: a small product
catalog on Spring Boot 1.5.22 and Java 8, written the way such services
were written then. Web, JPA on H2, validation, Actuator, JUnit 4 tests,
`javax` imports, `WebMvcConfigurerAdapter`, `findOne` and 1.x property
names.

It builds on JDK 8 only. Without a local JDK 8:

```bash
docker run --rm --user "$(id -u):$(id -g)" -e HOME=/tmp -e MAVEN_OPTS=-Duser.home=/tmp -v "$PWD":/project -v "$HOME/.m2":/tmp/.m2 -w /project eclipse-temurin:8u512-b09-jdk-noble ./mvnw -B clean verify
```

Six tests pass. Copy the folder somewhere else and run `git init` there
before starting an eval: the upgrade commits once per step.
