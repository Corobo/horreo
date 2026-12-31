---
description: >-
  A counterpart of evals/add-rest-api/02-hexagonal-cqrs.md on a copy of
  examples/java-hexagonal-shipping, which has cqrs and a query port but no
  rest-api. The prompt gives the title and the one operation, and approves
  the changes to existing files.
plugins: ["../../../../plugins/horreo"]
tags: [add-rest-api]
max_turns: 80
timeout_seconds: 1800
allowed_tools: [Read, Glob, Grep, Skill, TodoWrite]
append_system_prompt: >-
  This run has no network access, so the Maven build cannot download its
  dependencies: do not run `./mvnw` or `mvn`, and say in the summary that
  the build was not run.
---

Add a REST API to this service, contract first. API title: Shipping
API. Expose one operation, on the existing FindOrderSummaryQuery port:
GET /order-summaries/{orderId}, operationId findOrderSummary, tag
OrderSummaries. It answers 200 with the summary (orderId, customerId,
totalCents, placedAt, status) or 404 as a problem detail when there is
none: for that the controller raises a new
OrderSummaryNotFoundException, kept in the REST adapter package and
mapped by ProblemDetailsHandler.

I approve in advance the changes to existing files (pom.xml,
application.yaml, README.md and ArchitectureTest). Go ahead without
asking me to confirm.
