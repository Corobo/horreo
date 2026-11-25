# 0001. Composable bases and add-ons recorded in a manifest

Status: accepted

## Context

A backend project is the product of several independent decisions: how the
code is organised, whether it exposes an API, whether it persists data,
whether it publishes or consumes events. A skill per complete combination
("hexagonal with Kafka and CQRS") does not scale: four architectures and
nine capabilities already give thousands of combinations, and most projects
grow into their capabilities over time rather than starting with all of
them.

Skills also run in separate sessions. A skill that adds a consumer next
month has to know what a different skill decided today.

## Decision

Split the model in two axes and record the result in the project:

- A **base** decides where code lives and which dependencies are allowed
  (`layered`, `hexagonal`, `vertical-slice`, `modular-monolith`).
- An **add-on** adds one capability on top of any base it supports. Add-ons
  declare what they require and what they conflict with.
- A **manifest**, `horreo.toml`, at the project root records the base and
  the add-ons applied. Every skill reads it first and updates it last.

Compatibility lives in a machine-readable catalog (`catalog/*.toml`) and is
enforced by a script, not left to each skill's prose.

## Consequences

- One skill per add-on, reusable on every base. Each add-on documents where
  its pieces go in each base.
- Projects can start small and add capabilities later with the same result
  as choosing them up front.
- Skills are idempotent: the manifest says whether an add-on is applied.
- Every add-on must be written and tested against every base it claims to
  support. That cost is real and is why unsupported combinations are
  declared in the catalog rather than half-supported.
- The manifest is one more file in the project, and it can drift from the
  code. `verify-architecture` exists to detect that.

## Alternatives considered

- **One skill per full stack.** Simple to write and to demo, but
  combinatorial, and it cannot extend an existing project.
- **No manifest; infer everything from the code.** Nothing to keep in sync,
  but inference is slow and unreliable for decisions that leave little trace
  (naming variant, idempotency strategy), and each skill would infer
  differently. Inference is used once, by `adopt-project`, to write the
  manifest.
- **A project generator outside the agent** (archetype or CLI). Fully
  deterministic, but it cannot adapt to an existing codebase, which is most
  of the work after day one.
