# 0026. In a repository with a parent POM, scaffold-project generates a child of it

Status: accepted. Changes one point of
[ADR 0025](0025-a-skill-inside-a-monorepo-works-on-its-service.md), which
left `scaffold-project` as it was.

## Context

ADR 0025 made the skills behave on a service inside a monorepo, but left
its creation out: `scaffold-project` generated a complete project, with
its own wrapper, `spring-boot-starter-parent` and its own versions, and
turning it into a child of the repository's parent POM was a manual step.

The first real monorepo built with horreo showed what that step costs.
Its person had to work out what goes to the parent, rewrite the
service's `pom.xml`, delete the wrapper and correct the README, whose
commands were wrong from then on. It took two attempts: the plugin that
gives the Mockito agent its path was first left in `<pluginManagement>`,
where every new service would have had to declare it again. And it would
be repeated for each service.

## Decision

`scaffold-project` looks for a parent POM in the folders above the
target, up to the repository root. When there is one that reaches
`spring-boot-starter-parent`, the project is generated as its child, and
the user may ask for a complete project instead:

- `pom.xml` names the parent through `<relativePath>` and has no version
  of its own and, as a rule, no properties or plugin configuration.
- There is no wrapper: the README and the commands use the nearest one
  above.
- What the parent lacks (the module, ArchUnit's version, the Java
  version, the Mockito agent, Spring Modulith's bill of materials in a
  modular monolith) is added to it, as one diff the user confirms. It is the
  exception ADR 0025 already makes for the build files a service
  inherits. The versions the parent has are kept.
- The Java version and the Mockito agent go in the parent only when it
  lists no other module; otherwise the service has them. In the parent
  they would change modules that already work: the tests of one without
  Mockito would not start, and one with JaCoCo would lose its coverage
  report with a successful build and no warning.

Without a parent POM nothing changes: a complete project, as before.
horreo still does not create the parent, or anything else at the root.

## What was verified

Projects rendered and built (`verify`) in temporary repositories: a
hexagonal and a layered child, from the project folder and from the root
with `-pl … -am`; a child added to a monorepo whose first service had
been converted by hand, whose `pom.xml` came out the same but for an
explicit `groupId`; a child in a repository without a wrapper; a child
next to a module without Mockito, whose tests failed with the agent in
the parent and passed with it in the child; a module with JaCoCo, whose
report disappeared with the agent in the parent and stayed with
`@{argLine}`; and a complete project
outside any repository.

## Alternatives

- **Keep generating a complete project and document the conversion.**
  Rejected: it is mechanical, repeated for every service and easy to get
  half right, which is what a skill is for.
- **Generate the parent POM when there is none.** Rejected for the reason
  of ADR 0025: horreo does not generate monorepos.
- **Leave the Mockito agent in each service.** It never breaks a sibling,
  but repeats fifteen lines in every service of a repository where the
  parent exists to avoid it. Kept only for the case that needs it.
