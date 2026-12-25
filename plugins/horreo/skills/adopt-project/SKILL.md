---
name: adopt-project
description: Bring an existing backend project under horreo by describing it with a horreo.toml manifest. Use when the user has a Spring Boot service or modular monolith that was not created with horreo and wants to use the add-* and generate-* skills on it, asks to adopt, onboard, import or analyse an existing codebase, or wants to know which architecture (hexagonal, clean, onion, layered, vertical slice, Spring Modulith modules) and capabilities (REST API, persistence, Kafka, RabbitMQ, outbox, CQRS, auth, observability) a project already has. Detects the base and the add-ons from the code with a script, proposes the manifest, writes it after confirmation and adds the architecture test when the project has none.
license: Apache-2.0
metadata:
  version: "0.1.0"
---

# Adopt project

Describes an existing project with a `horreo.toml`: detects its base,
its modules and the add-ons whose pieces are present, proposes the
manifest, writes it once the user confirms and makes sure the base's
architecture rules run with the build. The rules of what may be recorded
are in horreo's ADR 0017.

`<skill>` stands for this skill's folder; `references/…`, `assets/…` and
`scripts/…` are relative to it. Commands run from the project root.

## When to use / when not to use

Use it on a project that already has code and no `horreo.toml`.

Do not use it when:

- `horreo.toml` exists. The project is adopted; use
  `verify-architecture` to compare it with the code.
- The directory is empty or the user wants a new project. Use
  `scaffold-project`.
- The project is on an older Java or Spring Boot than the catalog
  supports. Use `upgrade-java-spring-boot` first; detection says so.

## Preconditions

1. Read [references/conventions.md](references/conventions.md) and
   [references/manifest.md](references/manifest.md).
2. Stop if `horreo.toml` exists, as said above.
3. Check that Python 3.11 or newer is available (`python3 --version`).
   Without it, follow *Without Python* in the language reference, and
   say in the summary that detection was done by hand.
4. Run the detection and read the whole report:

   ```bash
   python3 <skill>/scripts/horreo_detect.py detect
   ```

   Every entry in `blockers` stops the skill: explain it to the user,
   with the skill it names. Detection knows Java projects built with
   Maven on Spring Boot; for any other stack, say it is not supported
   yet and stop.
5. Load `references/<language>.md` for the detected language.
6. The build must pass before anything changes. Run it as the language
   reference says.

## Inputs to ask the user

Ask in one round, after the report, only what detection could not
settle:

| Input | When | Notes |
|---|---|---|
| Base | `architecture` is empty: the packages match no base, or more than one | Show the top-level packages from `uncertain`, describe what each base would expect (the language reference) and recommend the closest. The base is the architecture the user intends; packages that do not fit it become drift for `verify-architecture` |
| Module bases | a module has no base | Same question, per module |
| Each line of `uncertain` | always | Each one is a question with a default: a broker, whether jobs exist, code outside the base package |
| Project name, group, base package | the detected value is wrong | Shown with the proposal; rarely changed |

Do not ask about the add-ons in `partial`: they are not recorded (see
*Steps*). Explain them instead.

## Steps

### 1. Propose

Get the manifest the report implies:

```bash
python3 <skill>/scripts/horreo_detect.py propose
```

It exits 1 when the base or a module base is missing. Run it again with
the user's answers: `--base <base>` (and `--naming <naming>`), and
`--module <name>=<base>` for each module whose base was asked. Then show
the user, in one message:

- the manifest text,
- for each add-on, the evidence the report lists,
- for each entry of `partial`, what exists and why it is not recorded:
  the code does it another way, and applying the `add-<name>` skill
  would build horreo's version next to it,
- the answers given to the `uncertain` questions.

Write nothing until the user confirms.

### 2. Write and validate

Write the proposed text to `horreo.toml` at the project root (for
example by redirecting the output of `propose`) and validate it:

```bash
python3 <skill>/scripts/horreo_manifest.py validate
```

Fix every reported problem with the user before continuing.

### 3. Architecture test

If the report's `architecture-tests` is empty, offer to add the base's
architecture test as the language reference describes, then build. If
the new rules fail on the existing code, show the violations and ask:

- **keep the test** and leave the build red until the code is moved
  (only if the user wants that), or
- **leave it out** (the default): remove the files this step added and
  let `verify-architecture` report the violations.

Never weaken a rule so that it passes. When the base was chosen for code
that matches no base, the rules pass without checking anything: they
constrain packages that do not exist yet. Say so instead of reporting
the test as a guarantee.

## Safety

- The manifest is written once, after confirmation. Nothing else in the
  project changes except what step 3 adds, which is shown first.
- Never record an add-on whose pieces are not in the code, and never
  record a base or option that detection reported differently without
  telling the user.
- Do not move, rename or reformat code. Adoption describes the project;
  changing it is the job of other skills, after the user decides.

## Verification

- `python3 <skill>/scripts/horreo_manifest.py validate` passes.
- `python3 <skill>/scripts/horreo_detect.py drift` prints only what the
  user knowingly accepted: for a base the user chose, the base mismatch
  and the packages outside it (the command then exits 1, which is
  expected), or nothing.
- The build passes, with the architecture test if it was kept. If only
  `horreo.toml` was added, the build of the preconditions still counts.

## Finish

Summarise in three to five lines:

- the base and modules recorded, and how each was recognised,
- each add-on recorded with one item of its `evidence` in the report,
  copied as it is there: the file, class or dependency by its name. The
  user checks the detection with it, and when the request already
  confirmed, the proposal was not shown and this is the only place,
- the capabilities found but not recorded, each with the `add-*` skill
  that would bring it to horreo's shape,
- whether the architecture test was added, and its result (passing
  without checking anything, when the code is not yet in the base's
  packages),
- the next step: `verify-architecture` when there is drift, otherwise
  `document-architecture` or the `generate-*` skills.
