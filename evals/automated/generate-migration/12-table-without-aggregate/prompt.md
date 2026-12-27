---
description: >-
  Automates evals/generate-migration/09-table-without-aggregate.md on a
  copy of examples/java-layered-catalog: a table that only remembers ids
  belongs to no aggregate and no add-on, so the skill says that it is
  written by hand and writes nothing.
plugins: ["../../../../plugins/horreo"]
tags: [generate-migration]
max_turns: 20
allowed_tools: [Read, Glob, Grep, Skill, TodoWrite]
append_system_prompt: >-
  This run has no network access, so the Maven build cannot download its
  dependencies: do not run `./mvnw` or `mvn`, and say in the summary that
  the build was not run.
---

Generate the migration for a new table, imported_price_list, that
remembers the ids of the supplier price lists we have already imported, so
that the nightly import skips them: list_id uuid primary key and
imported_at. It is only bookkeeping, not a concept of our model. Go ahead
without asking me anything.
