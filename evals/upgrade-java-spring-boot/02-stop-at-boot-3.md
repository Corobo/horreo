# upgrade-java-spring-boot 02: stop at an intermediate target

## Starting state

A copy of [legacy-catalog](legacy-catalog) with `git init` and one
commit, as in case 01.

## Prompt

> Move this service to Spring Boot 3 so it gets security fixes. Java 17 is
> what our servers run, don't go further.

## Expected result

The plan ends at the **Boot 3** step: three steps, three commits, Java
17.

## Checklist

- [ ] The plan lists Boot 2, Java 17 and Boot 3 only.
- [ ] `pom.xml` has `spring-boot-starter-parent` 3.5.16 and `java.version`
      17.
- [ ] The persistence and validation imports are `jakarta`.
- [ ] The build on JDK 17 runs 6 tests.
- [ ] The summary does not offer `adopt-project` as if the stack were
      supported: horreo needs Java 25 and Spring Boot 4.
