---
description: >-
  Automates evals/add-observability/01-vertical-slice-defaults.md on a copy
  of examples/java-vertical-slice-inventory, which has no compose file. The
  prompt accepts the defaults and approves the changes to existing files.
plugins: ["../../../../plugins/horreo"]
tags: [add-observability]
max_turns: 60
timeout_seconds: 900
allowed_tools: [Read, Glob, Grep, Skill, TodoWrite]
append_system_prompt: >-
  This run has no network access, so the Maven build cannot download its
  dependencies: do not run `./mvnw` or `mvn`, and say in the summary that
  the build was not run.
---

Add OpenTelemetry tracing, metrics, JSON logs and health probes. Use the
defaults: the OTLP endpoint http://localhost:4318 and a sampling of 1.0.

I approve in advance the changes to existing files (pom.xml and
application.yaml). Go ahead without asking me to confirm.
