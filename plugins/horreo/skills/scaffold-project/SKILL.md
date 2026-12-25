---
name: scaffold-project
description: Create a new backend project from scratch by interviewing the user about architecture and capabilities. Use when the user wants to start, bootstrap, scaffold or generate a new service, microservice or modular monolith, for example a Spring Boot project with hexagonal, clean, onion, layered or vertical slice architecture, Spring Modulith modules, DDD, CQRS, or an event-driven service with Kafka or RabbitMQ. Writes the horreo.toml manifest, generates the base structure with architecture tests, applies the chosen add-ons in dependency order and runs the build.
license: Apache-2.0
metadata:
  version: "0.1.0"
---

# Scaffold project

Creates a new project: interviews the user, writes and validates
`horreo.toml`, generates the base, applies the chosen add-ons and leaves a
green build. Inside a repository that already has a parent build file (a
monorepo), the project is generated as a child of it (horreo's ADR 0026).

`<skill>` stands for this skill's folder; `references/…` and `assets/…`
are relative to it. Commands run from the project root;
create the folder if it does not exist.

## When to use / when not to use

Use it to start a **new** project in an empty or non-existent directory.

Do not use it when:

- The directory already holds a project. Use `adopt-project` to describe
  it with a manifest instead.
- `horreo.toml` already exists. The project is scaffolded; use the `add-*`
  skills to add capabilities and the `generate-*` skills to add code.

## Preconditions

1. Decide the target directory with the user. If it contains anything other
   than version-control metadata, a licence or a README, stop and explain
   the two cases above.
2. Find out whether the target is inside a larger repository:
   `git rev-parse --show-toplevel`, run in the nearest folder that already
   exists, names a folder above the target. If it does, look for a parent
   build file there, as the language reference says, and say what you
   found when asking the inputs: with one, the project is generated as
   its child; without one, as a complete project of its own.
3. Read [references/conventions.md](references/conventions.md). It applies
   to everything this skill generates.
4. Check that Python 3.11 or newer is available (`python3 --version`). If it
   is not, follow the manual path described in
   [references/manifest.md](references/manifest.md) and at the end of the
   language reference, and say so in the final summary.

## Inputs to ask the user

Ask only what is needed, in one round where possible, offering the default
in each question. Use [references/choosing.md](references/choosing.md) to
recommend an option when the user is unsure; do not just list the choices.

| Input | Default | Notes |
|---|---|---|
| Language | `java` | Only languages with a `references/<language>.md` in this skill |
| Project name | none | Lowercase kebab-case, for example `orders-service` |
| Group | none | For example `com.acme` |
| Base package | group + project name without hyphens or a `-service` suffix | For example `com.acme.orders` |
| Starting point | none | A preset from `assets/catalog/presets.toml`, or a base chosen directly |
| Parent build file | the one found in the repository, if any | Only inside a larger repository. The user may prefer a complete project |
| Naming | the base's `default_naming` | Only for a base with naming variants. Written in the manifest even when it is the default |
| Modules | none | Only for a modular base: the name of each module (lowercase letters and digits, one per bounded context), its base from the catalog's `module_bases`, and its naming if that base has variants |
| Versions | horreo's tables | Do not ask one by one: the summary lists the ones the project will use, and the user may change any that has a key in *A project's own versions* of `references/java/versions.md` |
| Add-ons | the preset's, or none | The user may add to or remove from the preset |
| Add-on options | catalog defaults | Ask for options that have no default, such as the broker |

**Before writing anything, show the choices back as a short summary, ask
for confirmation and end the turn there.** A request that gives some
inputs, such as the name, the group and the architecture, confirms only
those: the defaults of the others are proposals until the user accepts
them. Go on in the same turn only if the request says to go ahead
without asking or confirms the choices in advance. That nobody may be
there to answer is not a confirmation: the summary and the question are
then the whole result, with no file or folder created, from the shell
either.

Only offer bases and add-ons whose `status` in the catalog is not
`planned`. If the user asks for a planned one, say it is not available yet
and offer the closest alternative. Say which ones are `experimental` when
offering them: one example of the horreo repository uses them and is
built continuously, but known gaps remain, listed in the reference of
each one's skill.

## Steps

### 1. Write the manifest

Write `horreo.toml` with `schema`, `[project]`, `[stack]` and
`[architecture]` (and `[[modules]]` for a modular base), following
[references/manifest.md](references/manifest.md). Add `[versions]` only
with the versions the user changed. **Do not write any
`[addons.*]` table yet**: each add-on records itself when it is applied.

Record the horreo release and validate it:

```bash
python3 <skill>/scripts/horreo_manifest.py stamp
python3 <skill>/scripts/horreo_manifest.py validate
```

Fix every reported problem before continuing.

### 2. Generate the base

Load `references/<language>.md` for the manifest's language and follow it.
It renders the templates under `assets/<language>/` and explains what each
generated file is for. For a child of a parent build file it says which
templates change and what the parent needs.

If there is no reference for the language, tell the user the language is
not supported yet and stop. Do not improvise a project layout.

### 3. Verify the base

Run the build as described in the language reference. It must pass before
any add-on is applied, so that a later failure can be attributed to the
add-on that caused it.

### 4. Apply the add-ons

With no add-ons, skip this step: the build of step 3 is the final one.
Otherwise compute the order:

```bash
python3 <skill>/scripts/horreo_manifest.py order <addon> <addon> …
```

The output lists the add-ons to apply, one per line, each after the ones it
requires. If the command reports that it added an add-on because another
one requires it, tell the user.

For each add-on, in that order, use the skill named `add-<addon>` (for
example `add-persistence`), passing the options the user chose and, for
a modular base, the modules it applies to (all of them unless the user
said otherwise). Each of
those skills validates compatibility, generates its code, runs the build
and records itself in the manifest.

If an `add-<addon>` skill is not available, do not imitate it from memory.
Tell the user which add-on was skipped and how to apply it later.

### 5. Initialise version control

If the directory is not inside a git repository, offer to run `git init`.
Do not commit; leave that to the user.

## Safety

- Never write into a directory that already holds a project.
- The renderer skips files that already exist and reports them. Never pass
  `--force`. If a file was skipped, show the user the difference between it
  and the template and let them decide.
- Outside the project folder, change only the parent build file the
  project inherits from, and only what the reference lists. Show the diff
  and get confirmation first. Never create a parent build file, and never
  write anything else at the repository root.
- Do not edit generated files to silence a failing test or architecture
  rule. Find the cause.

## Verification

Run the full build described in the language reference once more after the
last add-on, if there was any. It includes the unit tests and the architecture tests.

The work is finished only when:

- the build passes,
- `python3 <skill>/scripts/horreo_manifest.py validate` passes,
- `python3 <skill>/scripts/horreo_manifest.py addons` lists exactly the add-ons the
  user asked for, plus any that were required.

If the build fails and the cause cannot be fixed, report the failing step
and its output. Never present a project with a failing build as done.

## Finish

The manifest is already up to date: this skill wrote the base and each
add-on recorded itself. Summarise in three to five short lines, one
sentence each, as [references/conventions.md](references/conventions.md)
says:

- first, in one line each and counted in the five, whatever the *Finish*
  of an add-on applied here says must be done or provided outside the
  project for the service to work, such as in the identity provider or in
  another service, with the values it gives; if the lines run out, join
  the points below and keep these,
- the base, naming, modules and add-ons applied, and any add-on that was
  skipped,
- where the code lives (the main packages) and, for a child of a parent
  build file, what changed in the parent,
- how to build and run the project; with no web server, message listener
  or scheduled job, that it starts and exits at once (not a
  `modular-monolith`, which keeps running),
- any version the user chose, and that only this project's build has
  verified it,
- a suggested next step. A new project has no business code yet, so an
  API or a consumer applied now is empty: the usual next steps are
  `generate-aggregate`, `generate-use-case`, then `generate-endpoint`
  for each operation and `generate-event-handler` for each event to
  consume. `add-container-setup` runs it locally with its services.
