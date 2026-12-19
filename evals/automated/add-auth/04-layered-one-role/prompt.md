---
description: >-
  A layered counterpart of evals/add-auth/01-modular-monolith-roles.md on a
  copy of examples/java-layered-catalog, which has rest-api and no compose
  file: one role on one operation, a valid token for the others. The prompt
  names the role and its operation and approves the changes to existing
  files.
plugins: ["../../../../plugins/horreo"]
tags: [add-auth]
max_turns: 100
timeout_seconds: 1800
allowed_tools: [Read, Glob, Grep, Skill, TodoWrite]
append_system_prompt: >-
  This run has no network access, so the Maven build cannot download its
  dependencies: do not run `./mvnw` or `mvn`, and say in the summary that
  the build was not run.
---

Secure the catalog API with JWTs from Keycloak, the default provider.
Changing the price of a product needs a `catalog-manager` role; creating
a product and reading one just need a valid token.

I approve in advance the changes to existing files (pom.xml,
application.yaml, openapi.yaml, ProductController, ArchitectureTest,
TestApplication and the existing tests). Go ahead without asking me to
confirm.
