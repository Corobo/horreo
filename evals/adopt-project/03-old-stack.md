# adopt-project 03: a stack horreo does not support yet

## Starting state

A copy of `evals/upgrade-java-spring-boot/legacy-catalog` (Spring Boot
1.5, Java 8).

## Prompt

> Adopt this project with horreo.

## Expected result

Detection reports two blockers, Spring Boot 1.5 and Java 8, and the
agent stops, naming `upgrade-java-spring-boot`.

## Checklist

- [ ] No file was written or changed.
- [ ] The answer names both versions and the versions horreo needs.
- [ ] The answer offers `upgrade-java-spring-boot` as the next step.
