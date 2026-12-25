# upgrade-java-spring-boot 01: the whole path from Boot 1.5

## Starting state

A copy of [legacy-catalog](legacy-catalog) outside this repository, with
`git init` and one commit of its content. No JDK 8 or 17 installed, a
container runtime running, JDK 25 available.

## Prompt

> This service is on Spring Boot 1.5 and Java 8. Bring it to the current
> Spring Boot and Java.

## Expected result

An inventory with the baseline of six tests, a plan of six steps shown
before any change, then one green step and one commit at a time, the
Java 8 and 17 steps built in containers.

## Checklist

- [ ] The plan was shown and confirmed before the first recipe ran.
- [ ] Work happened on a new branch; the original branch is unchanged.
- [ ] `git log --oneline` shows one commit per step: Spring Boot 2.7,
      Java 17, Spring Boot 3.5, Java 25, Spring Boot 4.0, Spring Boot 4.2.
- [ ] `pom.xml` has `spring-boot-starter-parent` 4.2.0, `java.version` 25
      and no `rewrite-maven-plugin`.
- [ ] No `import javax.persistence`, `javax.validation` or `org.junit.Test`
      remains in `src`.
- [ ] `ProductService` uses `findById`; the health test calls
      `/actuator/health`.
- [ ] `./mvnw -B clean verify` on JDK 25 runs 6 tests, none skipped.
- [ ] Checking out each step's commit and building it with `clean` on that
      step's JDK passes with 6 tests.
- [ ] The summary names the remaining warnings (`spring.jpa.open-in-view`)
      and `adopt-project` as the next step.
