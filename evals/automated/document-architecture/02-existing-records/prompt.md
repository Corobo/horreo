---
description: >-

  Automates evals/document-architecture/02-existing-records.md on a copy
  of examples/java-layered-catalog with three decision records of its own
  in doc/adr, with the questions answered in the prompt: the README gets
  the section between markers with the layered diagram, and the records
  of the base and the two add-ons are added as 0004 to 0006 in that
  folder, with its Deciders header.
plugins: ["../../../../plugins/horreo"]
tags: [document-architecture]
max_turns: 60
timeout_seconds: 900
allowed_tools: [Read, Glob, Grep, Skill, TodoWrite]
append_system_prompt: >-
  This run has no network access, so the Maven build cannot download its
  dependencies: do not run `./mvnw` or `mvn`, and say in the summary that
  the build was not run.
---

Add the architecture to the README and the decisions that are missing.

Use `README.md` at the root and the records folder the project already
has, `doc/adr`, with the header its records use; the deciders are the
catalog team. Write one record for each choice that has none, and take
the context of each from what the code shows instead of asking me. Keep
the text the README has today and add the new section after it. Go
ahead without asking me to confirm.
