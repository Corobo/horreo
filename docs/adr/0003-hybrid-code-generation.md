# 0003. Hybrid code generation: templates plus agent

Status: accepted

## Context

There are two obvious ways to make an agent produce project code, and both
fail at one end:

- **Templates only** are reproducible but rigid. They cover the files that
  look the same in every project and break as soon as the project differs
  from what the template assumed.
- **Prose only** adapts to anything but drifts. Two runs give two different
  build files, and details such as plugin configuration are exactly where a
  model is most likely to be confidently wrong.

## Decision

Use each tool for what it is reliable at:

| Kind of output | Produced by |
|---|---|
| Files that are the same in every project (build skeleton, wrapper, base configuration, architecture test scaffolding) | Templates in `assets/<language>/`, rendered by `render.py` |
| Decisions and checks with one right answer (manifest validation, compatibility, add-on order) | Scripts |
| Code that depends on the project (domain model, use cases, adapters, where a piece fits in existing code) | The agent, following `references/<language>.md` |

Scripts are limited to deterministic work. They never generate
domain-specific code.

Templates use a single `{{name}}` placeholder syntax with no conditionals
or loops. A template that needs logic is a sign that the content belongs in
a reference for the agent instead.

## Consequences

- The parts most likely to break a build are identical in every run.
- References describe conventions and show examples; the agent adapts them,
  so skills work on existing projects, not only on fresh ones.
- Generated projects are not byte-for-byte reproducible. Correctness is
  established by verification instead: every skill ends by running the
  build, the tests and the architecture rules.
- Where a skill has both, its templates and its reference have to stay
  consistent. The verified examples are what catches a mismatch.
- The add-on skills ship no templates. Their code is inserted into an
  existing project (packages that depend on the base and the naming
  variant, migrations numbered after the existing ones, edits to the
  build file and the configuration), so it is written by the agent from
  complete code listings in the reference. The examples and the test of
  pinned versions keep those listings honest.

## Alternatives considered

- **A full template engine** with conditionals per base and add-on. It
  recreates a project generator inside the skill, with the combinatorial
  growth [0001](0001-composable-bases-and-addons.md) avoids.
- **No templates.** Simplest to maintain, but the least reliable where
  reliability matters most.
