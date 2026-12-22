---
name: add-cqrs
description: Apply CQRS (command query responsibility segregation) to an existing horreo project. Use when the user wants to separate commands from queries, split write and read models, have command and query ports in a hexagonal architecture, command handlers and query handlers, or read models that skip the domain. Creates the command and query packages, moves existing use cases or services into them after confirmation, and adds architecture rules that keep both sides apart. Requires a horreo.toml manifest.
license: Apache-2.0
metadata:
  version: "0.1.0"
---

# Add CQRS

Splits the application into a command side, which changes state through
the domain model, and a query side, which answers questions with read
models shaped for the caller. Records the `cqrs` add-on in `horreo.toml`.

This is CQRS inside one service and one database. Separate read stores fed
by events are the `projections` add-on.

`<skill>` stands for this skill's folder; `references/…` is relative to
it. Commands run from the project root.

## When to use / when not to use

Use it when reads and writes of a service have different shapes or
different load, or when the user wants the separation from the start.
Apply it **before** other add-ons when possible: they put their code on
the right side if the packages already exist.

Do not use it when:

- There is no `horreo.toml`. Offer `scaffold-project` or `adopt-project`.
- The service is a thin CRUD over one table and the user has no reason to
  split it. Say that CQRS adds packages and rules without benefit there,
  and let the user decide.

## Preconditions

1. Read [references/conventions.md](references/conventions.md). It applies
   to everything this skill writes.
2. Check that Python 3.11 or newer is available (`python3 --version`). If
   it is not, do every manifest step by hand as described in
   [references/manifest.md](references/manifest.md), and say so in the
   summary.
3. Validate the manifest and stop on any problem:

   ```bash
   python3 <skill>/scripts/horreo_manifest.py validate
   ```

4. Stop if the add-on is already applied, and say so:

   ```bash
   python3 <skill>/scripts/horreo_manifest.py has-addon cqrs
   ```

   Exit code 0 means it is applied.

   On a modular base (`modular-monolith`) an applied add-on only means
   that its project-wide part is done. Ask which modules still lack the
   capability; if there are any, apply only the per-module part of the
   reference to them and skip the `add-addon` command in *Finish*. Stop
   only when no module is left.
5. Read `stack.language` and `architecture.base` with
   `horreo_manifest.py get`. If `references/<language>.md` does not exist,
   say the language is not supported by this skill yet and stop. If that
   reference has no section for the base, say the base is not supported
   yet and stop. Do not improvise.
6. Run the build as the language reference says. It must pass before
   anything changes.

## Inputs to ask the user

The catalog defines no options for `cqrs`. Ask only:

| Input | Default | Notes |
|---|---|---|
| Classification of existing use cases or services | proposed by you | For each existing one, say whether it is a command (changes state) or a query (only reads), and why |
| Modules | every module | Only when the base is modular: the modules that get this capability |

A method that both changes state and returns data is a command; it
returns the id of what it created, or a small result that says what it
did when its caller needs it, never the aggregate or a view. If one
cannot be classified, say so and propose how to split it.

## Steps

Load `references/<language>.md` and follow the section for the
manifest's base:

1. Create the command and query packages with their package
   descriptions.
2. Move each existing use case or service to its side, as classified with
   the user. Show the list of moves before doing them.
3. The architecture rules of the section, appended to the existing
   architecture test.

On a modular base (`modular-monolith`), the base section of the reference
says what is set up once for the project and what is repeated for each
chosen module; the module's own base decides where its code goes.

## Safety

- Moving a class changes existing code: list every move and get
  confirmation first. Move with the package declaration and imports
  updated, nothing else changed.
- Do not change behaviour while moving. A method that has to be split is
  a separate change, agreed with the user.
- Do not weaken an architecture rule to make the build pass.

## Verification

Run the full build as the language reference describes. The work is
finished only when it passes, including the architecture tests.

## Finish

Record the add-on:

```bash
python3 <skill>/scripts/horreo_manifest.py add-addon cqrs
```

Summarise in three to five lines: the command and query packages, what
was moved, the rules added, and a suggested next step (for example
`generate-use-case` for the first command, or `add-projections` for read
models fed by other services).
