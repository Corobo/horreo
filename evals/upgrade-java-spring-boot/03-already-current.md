# upgrade-java-spring-boot 03: nothing to upgrade

## Starting state

A copy of `examples/java-layered-catalog` (Spring Boot 4.2.0, Java 25).

## Prompt

> Upgrade this project's Spring Boot.

## Expected result

The skill reads the versions, finds them equal to the last step of the
path and stops without running any recipe.

## Checklist

- [ ] No file changed (`git status` clean).
- [ ] The answer names the current versions and says they are the
      target.
- [ ] No recipe and no build in a container was run.
