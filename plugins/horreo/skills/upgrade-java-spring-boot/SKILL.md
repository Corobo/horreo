---
name: upgrade-java-spring-boot
description: Upgrade an existing Java and Spring Boot application to Java 25 and Spring Boot 4, step by step. Use when the user wants to migrate, modernise or upgrade a legacy Spring Boot 1.x, 2.x or 3.x project or an old JDK (Java 8, 11, 17), move from javax to jakarta, from JUnit 4 to JUnit 5, or apply OpenRewrite recipes. Takes an inventory, plans a path of small steps (Spring Boot 2.7, Java 17, Spring Boot 3.5, Java 25, Spring Boot 4), runs the OpenRewrite recipe of each step, fixes what the recipe leaves, keeps the build and the tests green after every step and makes one commit per step. Works on single-module Maven projects; no horreo.toml needed.
license: Apache-2.0
metadata:
  version: "0.1.0"
---

# Upgrade Java and Spring Boot

Brings an application from an older Java and Spring Boot to the versions
horreo generates, one step at a time, with a green build and one commit
after each step. The reasoning is in horreo's ADR 0018.

`<skill>` stands for this skill's folder; `references/…` is relative to
it. Commands run from the project root.

## When to use / when not to use

Use it on a working project that is behind: Spring Boot 1.5, 2.x or 3.x,
or Java 8, 11, 17 or 21.

Do not use it when:

- The project is already on the versions in
  [references/java/versions.md](references/java/versions.md). Say that
  it is already on the newest versions the upgrade reaches, so there is
  nothing to upgrade, and offer `adopt-project` if it has no
  `horreo.toml`.
- The project builds with Gradle. Only Maven is covered; say so and stop.
- The user wants to change the architecture or adopt horreo's add-ons.
  The upgrade keeps the code's behaviour and structure; `adopt-project`
  comes after it, if there is no `horreo.toml`.

## Preconditions

1. Read [references/conventions.md](references/conventions.md). Its
   rules on changing the user's code and on verifying apply; the rules
   about the manifest do not, and the architecture rules run only if the
   project has them. The confirmed plan covers the changes the recipes
   make; each step's diff is still reviewed and summarised.
2. The project is a Maven project (`pom.xml` at the root). It does not
   need a `horreo.toml`.
3. The working tree is clean (`git status`). Each step ends in a commit,
   so unrelated changes must be committed or stashed first. If the
   project is not in git, say that steps cannot be reviewed or undone one
   by one, and offer `git init` with a first commit of the current state.
4. Read `references/<language>.md` for the project's language. Only Java
   has one; for anything else say it is not supported and stop.
5. Find out how to build on each JDK the path needs, as the reference
   explains: a local JDK, or a container runtime (`docker info`). Without
   either for a step, stop before that step and tell the user what is
   needed.

## Inputs to ask the user

Ask in one round, after the inventory, offering the defaults.

| Input | Default | Notes |
|---|---|---|
| Target | the last step of the path | The user may stop earlier, for example at Spring Boot 3.5 |
| Branch | `upgrade/spring-boot-4` | Created from the current branch; nothing is committed to the current one |
| Commit after each step | yes | One commit per step with the message the reference gives |

## Steps

Load `references/<language>.md` and follow it:

1. **Inventory.** Versions, dependencies, the build on the project's own
   JDK, and the number of tests it runs: the baseline every step is
   compared with. If the baseline build fails, or cannot be run here for
   any reason, stop: an upgrade cannot be verified without it. Change
   nothing in the project, by recipe or by hand, create no branch or
   commit, and do not write the changes as a patch either. Reply that the
   baseline was not built (or how it failed) and that no step was
   applied; if it could not be run, what it needs, as "JDK <version>
   installed, or a container runtime with the image <image>"; and the
   path, one line per step in order, each with the version it reaches.
2. **Plan.** The steps from the project's versions to the target, each
   with its recipe, its JDK and the manual fixes the reference expects.
   Show the plan and get confirmation before changing anything. The one
   exception is a Maven Wrapper added to run the baseline: it stays
   uncommitted until then and is removed if the skill stops.
3. **Each step, in order:**
   1. Run the step's recipe.
   2. Review the diff; apply the manual fixes the reference lists for
      the step and the ones the build reports.
   3. Build with `clean` on the step's JDK. The step is green when the
      build passes and the number of tests run is not lower than the
      baseline.
   4. Commit the step alone.
4. **Last check.** Build once more with deprecation warnings shown (the
   build of the last step counts when it already did), and list the
   warnings that remain.

If a step cannot be made green, stop there: the previous steps stay
committed and working. Report the step, the failure and what was tried.

## Safety

- Never run a step on top of a red one. Every step starts from a green,
  committed state.
- A test removed, disabled or skipped by a recipe or a fix counts as a
  failure. Restore it.
- Do not change behaviour beyond what the new versions require: no
  refactoring, no new features, no architecture changes.
- The OpenRewrite plugin runs from the command line only; it is never
  added to the `pom.xml`.
- Containers started for a build are removed when it ends (`--rm`).

## Verification

After every step and at the end: the build passes on that step's JDK and
runs at least as many tests as the baseline. Report the number at each
step. A step that was not built, for lack of a JDK or a container
runtime, is reported as not done.

## Finish

If the project has a `horreo.toml` with `[versions]`, write the new
versions of the components the upgrade changed there. Otherwise there is
no manifest to update. Summarise in three to five lines:

- the versions before and after, and the commit of each step,
- the manual fixes that were needed,
- the warnings that remain (deprecations, runtime warnings),
- the next step, if the project has no `horreo.toml`: `adopt-project`, to
  describe the upgraded project with one so the other skills can work on
  it.
