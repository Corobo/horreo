---
name: document-architecture
description: Write or update the architecture documentation of a horreo project from its horreo.toml manifest and its code. Use when the user wants to document the architecture, add an architecture section or diagram to the README, draw a Mermaid diagram of the layers, ports and adapters, features or modules, or write architecture decision records (ADRs) for the base and the capabilities in use (hexagonal, clean, onion, layered, vertical slice, modular monolith, CQRS, outbox, Kafka, RabbitMQ, OAuth2, OpenTelemetry). Keeps its README section between markers so a second run updates it in place, and only adds ADRs that are missing. Reads the manifest and never changes it.
license: Apache-2.0
metadata:
  version: "0.1.0"
---

# Document architecture

Writes what the manifest and the code say about a project's architecture
where a reader will look for it: a section of the README with a Mermaid
diagram drawn from the real packages, a table of the capabilities in use
and where they live, and one decision record per choice. It reads the
manifest and never writes it (horreo's ADR 0017).

`<skill>` stands for this skill's folder; `references/…` and
`scripts/…` are relative to it. Commands run from the project root.

## When to use / when not to use

Use it on a project with a `horreo.toml`, after scaffolding or adoption,
and again whenever the base, the modules or the add-ons change.

Do not use it when:

- There is no `horreo.toml`. Use `adopt-project` first.
- The user wants API reference documentation. The OpenAPI and AsyncAPI
  documents of the project are that; this skill links to them.

## Preconditions

1. Read [references/conventions.md](references/conventions.md).
2. Check that Python 3.11 or newer is available (`python3 --version`).
   Without it, draw the diagram by hand as *Without Python* in the
   language reference says, and say so in the summary.
3. Validate the manifest and stop on any problem:

   ```bash
   python3 <skill>/scripts/horreo_manifest.py validate
   ```

4. Read `stack.language` with `horreo_manifest.py get`. If
   `references/<language>.md` does not exist, say the language is not
   supported yet and stop.
5. Check that the code matches the manifest:

   ```bash
   python3 <skill>/scripts/horreo_detect.py drift
   ```

   If it reports drift, the documentation would describe the manifest,
   not the code. Say so, and offer `verify-architecture` first; continue
   only if the user wants to.

## Inputs to ask the user

Ask in one round, offering the defaults.

| Input | Default | Notes |
|---|---|---|
| README | `README.md` at the root | Created if missing |
| Decision records folder | the existing one (`docs/adr`, `doc/adr`, `adr`), or `docs/adr` | Existing records keep their format and numbering |
| Decision records | one per choice that has none | The base, and each add-on in the manifest |

## Steps

Load `references/<language>.md` and follow it:

1. **Diagram.** Draw it from the manifest and the packages:

   ```bash
   python3 <skill>/scripts/horreo_diagram.py
   ```

2. **Decision records.** Find the ones this skill wrote before (they
   carry a `horreo:decision` marker) and the next free number. A `base`
   marker naming another base than the manifest's means the base
   changed: write a new record that supersedes it. Write one
   record for each choice that has none, from the reference's templates,
   with what the project actually uses (broker, modules, packages).
3. **README section.** Between the markers the reference gives: the
   base in two or three sentences, the diagram, the table of add-ons,
   links to the decision records and to the API contracts. If the
   markers exist, replace only what is between them. Otherwise the
   section goes right after any architecture text the README already has
   (a heading with "Architecture", a diagram, a description of the
   packages or modules), or at the end when there is none. When there is
   such text, ask whether the new section should replace it; the default
   is to keep it and add the new section after it.
4. Show the changes as a diff before writing over anything that exists.

## Safety

- Only the text between the markers is ever replaced. The rest of the
  README is the user's.
- Never edit or renumber an existing decision record. A choice that
  changed (a new base, a removed add-on) gets a new record that says
  which one it supersedes; changing the old record's status is offered,
  not done.
- Describe what exists. No capability, module or package that is not in
  the manifest and the code.

## Verification

- Every relative link in the new section resolves.
- The diagram renders, when a Mermaid renderer is available as the
  reference describes; otherwise say it was not rendered.
- Running the skill again changes nothing: on a later run, keep the
  prose of the existing section unless the manifest or the code changed
  what it says, and regenerate the diagram and the table, which must come
  out the same.

No build is needed: only documentation changes.

## Finish

The manifest is unchanged: this skill only reads it. Summarise in three
to five lines: the README section written or updated, the decision
records added (with their numbers), anything left out and why, and a
suggested next step.
