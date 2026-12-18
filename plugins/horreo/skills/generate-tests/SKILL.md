---
name: generate-tests
description: Generate tests for code that already exists in a horreo project, of the kind each layer calls for. Use when the user wants to add tests, unit tests, integration tests, cover a class, raise coverage or test an untested aggregate, use case, service, repository, controller, endpoint or listener, for example "write tests for CancelOrderService" or "this adapter has no tests". Picks the test type from where the class lives in the project's base (plain unit tests for the domain, in-memory fakes for use cases, Testcontainers for persistence and messaging adapters, MockMvc web tests for HTTP), writes them, and reports any behaviour that looks wrong instead of asserting it. Requires a horreo.toml manifest.
license: Apache-2.0
metadata:
  version: "0.1.0"
---

# Generate tests

Writes the tests that existing code is missing, choosing the kind of
test from the layer the code is in. It changes test sources only. The
manifest is read, never changed.

`<skill>` stands for this skill's folder; `references/…` and `assets/…`
are relative to it. Commands run from the project root.

## When to use / when not to use

Use it when code in a project created or adopted with horreo has no
tests, or tests that miss part of its behaviour.

Do not use it when:

- There is no `horreo.toml`. Offer `scaffold-project` for a new project or
  `adopt-project` for an existing one.
- The code does not exist yet. The `generate-*` skills that write code
  write its tests with it.
- The goal is to check where code lives and what it depends on. That is
  the architecture test the base already has, and `verify-architecture`.

## Preconditions

1. Read [references/conventions.md](references/conventions.md), in
   particular its table of tests.
2. Check that Python 3.11 or newer is available (`python3 --version`). If
   it is not, read the manifest by hand as described in
   [references/manifest.md](references/manifest.md), and say so in the
   summary.
3. Validate the manifest and stop on any problem:

   ```bash
   python3 <skill>/scripts/horreo_manifest.py validate
   ```

4. Read `stack.language` and `architecture.base` with
   `horreo_manifest.py get`, and the applied add-ons with
   `horreo_manifest.py addons`. If `references/<language>.md` does not
   exist, say the language is not supported by this skill yet and stop.
   If that reference has no section for the base, say the base is not
   supported yet and stop. Do not improvise.
5. The build must pass before anything changes. A project whose tests
   already fail is fixed first, not covered further.

## Inputs to ask the user

| Input | Default | Notes |
|---|---|---|
| What to test | none | A class, a package, a module, or "whatever has no tests" |
| Module | none | Only when the base is modular and the target is not a single class |

If the target is broad (a package, a module, "whatever has no tests"),
list the classes found without tests, grouped by the kind of test each
needs, then stop and let the user choose. Write nothing until they
answer, even when the request asks for all of them or says to go
ahead: the list is how they see the scope before it lands.
Skip what needs no test of its own: records without rules, interfaces,
configuration classes, generated code, and classes whose behaviour is
already covered through another test.

## Steps

Load `references/<language>.md` and follow it, for each class:

1. **Classify it**: find the layer from its package, using the
   reference's table for the base. The layer decides the kind of test.
2. **Read it and list its behaviours**: what it does on the successful
   path, each rule it enforces, each way it refuses, each edge of its
   inputs. Show the list for anything larger than a small class.
3. **Reuse what the tests already have**: fakes, container
   configuration, builders of test data. Follow the style of the tests
   next to it.
4. **Write one test per behaviour**, named as a sentence that states it.
   Assert what the caller can observe, not how the class does it.
5. **Run them.** A test that fails right after it was written is a
   finding, not a nuisance: see *Safety*.

## Safety

- Change test sources only. If a class cannot be tested without changing
  it (logic in a constructor that needs a database), stop and tell the
  user what would have to change and why; do not change it here. If
  only part of its behaviour is out of reach (a value taken from the
  system clock), test the rest and name what was left unasserted.
- **Do not turn a bug into a specification.** If the code does something
  that contradicts its name, its documentation, or a rule stated
  elsewhere in the project, do not write a test that asserts it. Report
  it, with the input that shows it, and leave that behaviour untested.
- No mocks where the conventions call for a fake or the real technology.
  No tests of private methods, getters, or the framework itself.
- Do not weaken or delete an existing test to make a new one pass.
- Adding a method to an existing fake or a container to the existing
  test configuration changes existing files: show the diff.

## Verification

Run the full build as the language reference describes. Tests that use
containers need a container runtime; if none is available, say so and
report those tests as written but not run.

The work is finished only when the build passes with the new tests, and
each new test was seen to run (it appears in the build output with the
expected number of tests).

## Finish

The manifest is not changed. Summarise in three to five lines: what was
covered and with which kind of test, the fakes or fixtures added, what
was skipped and why, and above all any behaviour that looked wrong and
was reported instead of asserted.
