---
description: >-
  Automates evals/add-event-sourcing/02-aggregate-without-events.md on a
  copy of examples/java-hexagonal-shipping, with the event the manual case
  has the agent propose agreed in the prompt, the question about existing
  data answered and the changes to existing files approved.
plugins: ["../../../../plugins/horreo"]
tags: [add-event-sourcing]
max_turns: 150
timeout_seconds: 2400
allowed_tools: [Read, Glob, Grep, Skill, TodoWrite]
append_system_prompt: >-
  This run has no network access, so the Maven build cannot download its
  dependencies: do not run `./mvnw` or `mvn`, and say in the summary that
  the build was not run.
---

I want the Shipment aggregate event sourced, so we keep the full history
of every shipment. Its table only holds test data, nothing needs to be
kept. Shipment records no events today; its only change of state is
being prepared, so the one event is `ShipmentPrepared`, carrying the
shipment id, the order id and the time, and setting the status to
PREPARING. I know the add-on is experimental.

I approve in advance the changes to existing files (Shipment, its
persistence adapter and their tests, InMemoryShipmentRepository,
ArchitectureTest and pom.xml if needed). Go ahead without asking me to
confirm.
