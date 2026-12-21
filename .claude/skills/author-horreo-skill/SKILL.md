---
name: author-horreo-skill
description: Internal guide for working on the horreo repository itself. Use when adding a new skill, extending a skill to another base or language, adding a base or an add-on to the catalog, or changing shared references, scripts or templates. Not distributed with the plugin.
---

# Author a horreo skill

How to add or extend skills in this repository so they stay consistent,
self-contained and verified. Read `AGENTS.md` first; its rules apply.

## Model in one paragraph

A project has a **base** (where code lives) and **add-ons** (capabilities),
recorded in `horreo.toml`. The catalog in `catalog/` says what exists and
what is compatible; `shared/scripts/horreo_manifest.py` enforces it. Skills
are folders under `plugins/horreo/skills/`. The reasoning is in
`docs/adr/`.

## Anatomy of a skill

```
plugins/horreo/skills/<name>/
├── SKILL.md              # language-agnostic flow, under 500 lines
├── shared.txt            # shared files this skill needs (one path per line)
├── references/
│   ├── <language>.md     # own: language-specific steps
│   └── …                 # synced copies; never edit these
├── assets/<language>/    # own: templates with {{placeholders}}
├── assets/catalog/       # synced
└── scripts/              # synced
```

`SKILL.md` frontmatter: `name` (equal to the folder), `description` (what
it does **and when to use it**, with the words a user would type, at most
1024 characters, on one line), `license: Apache-2.0`,
`metadata.version` (quoted, for example `"0.1.0"`).

`SKILL.md` body, in this order: *When to use / when not to use*,
*Preconditions*, *Inputs to ask the user*, *Steps*, *Safety*,
*Verification*, *Finish*. Use `plugins/horreo/skills/scaffold-project` as
the model.

## Rules that are easy to break

- **Self-contained.** A skill never links outside its folder. To share a
  file, put it in `shared/` (or `catalog/`), list it in the skill's
  `shared.txt` and run `python3 tools/sync_shared.py`.
- **Language-agnostic flow.** `SKILL.md` says *what* to do; anything
  specific goes in `references/<language>.md`, loaded on demand. The skill
  must tell the agent to stop if that reference does not exist.
- **Scripts only for deterministic work.** Validation, ordering and
  rendering are scripted. Code that depends on the project is written by
  the agent from the reference. See ADR 0003.
- **Templates have no logic.** One `{{name}}` syntax, no conditionals. If a
  template needs a branch, split it into folders or move the content to the
  reference. Variants that differ only in names use a vars file (see
  `hexagonal-namings.toml`).
- **Versions are looked up, never remembered.** Check the official release
  metadata, then update `shared/references/java/versions.md`, the templates
  and the examples together. Changing a version already in the table is
  the owner's decision (`AGENTS.md`, rule 4).
- **Catalog status tells the truth.** An entry is `planned` until its skill
  exists and an example verifies it. Only then change it to `stable` or
  `experimental`. `experimental` means known gaps remain, listed in the
  ROADMAP and under **Not built yet** in its reference; its skill says
  so up front. It may already be used by an example that CI builds, as
  `event-sourcing` and `saga` are (ADR 0019, ADR 0020).

## Adding an add-on skill

1. Check the catalog entry in `catalog/addons.toml`: `requires`,
   `conflicts`, `supported_bases`, options and defaults.
2. Create `plugins/horreo/skills/add-<name>/` with `SKILL.md` and
   `shared.txt` (at least `conventions.md`, `manifest.md`, the language's
   `versions.md` and `layouts.md`, `horreo_manifest.py`, and the catalog
   files).
3. In *Preconditions*: validate the manifest; stop if `has-addon <name>`
   succeeds; stop if the base or language is not supported, explaining why.
4. Write `references/<language>.md` with **one section per supported
   base**, stating exactly where each piece goes in that base, the
   dependencies to add, the configuration, the tests and any architecture
   rule to append to `ArchitectureTest`.
5. In *Finish*: record the add-on with `horreo_manifest.py add-addon`.
6. Dogfood it (below), then set the catalog `status`.
7. Add two or three cases under `evals/add-<name>/`.

## Adding a generator skill

A generator (`generate-*`) adds one piece of ordinary code, many times
over the life of a project. The decisions are in ADR 0012; use
`plugins/horreo/skills/generate-aggregate` as the model.

1. It **reads the manifest and never writes it**: no `add-addon`, and
   *Finish* says the manifest is unchanged.
2. *Preconditions* run `has-addon` for each add-on that shapes the
   output. A missing optional add-on shrinks the output and is said up
   front; a missing required one stops the skill and names the `add-*`
   skill that provides it.
3. Idempotency is "the target already exists": the skill looks for the
   class, operation or event and stops if it is there.
4. `references/<language>.md` opens with a table of what the generator
   means on each base, then one section per base. A `modular-monolith`
   section asks for the module and defers to the section of the
   module's base, listing only the differences.
5. Each generator does one thing and names the next one in its summary.
   It creates a piece owned by another generator only when it cannot
   compile without it.
6. Listings leave out the imports of the project's own classes and say
   so once; where the project already has code of the same kind, its
   habits win over the listing.
7. Tests of the layer being written are part of the output.
8. Dogfood it **cold**: give a fresh agent only a copy of the skill
   folder, a scratch copy of an example and a user-style request, on at
   least two bases, and ask it to report every point where it had to
   guess. Rebuild its result yourself; its report is not verification.

## Adding a delivery skill

A delivery skill (`add-container-setup`, `add-github-actions`) prepares
a project to be run or shipped. The decisions are in ADR 0013.

1. Like a generator, it **reads the manifest and never writes it**, and
   it is not in the catalog. The files it writes are the record that it
   ran; idempotency is "the file already exists".
2. What it writes follows the add-ons in the manifest. Listings that
   several skills may write (a compose service) live once in `shared/`
   (`java/compose.md`), so an add-on applied later writes the same block.
3. An add-on that needs something from a delivery skill adds it only if
   the delivery file exists, and otherwise names the delivery skill in
   its summary. Both orders of application must work.
4. Verify by running it (`docker build`, `docker compose up --wait`, the
   CI commands locally). What cannot run locally, such as a workflow on
   GitHub, is marked `**Not built yet:**` in the reference.

## Lifecycle and upgrade skills

`adopt-project`, `verify-architecture` and `document-architecture` work
on a project as a whole; `upgrade-java-spring-boot` brings an older one
to the supported stack. The decisions are in ADR 0017 and ADR 0018.

- None of them is in the catalog. Only `adopt-project` writes the
  manifest (once, after confirmation); the others read it, and the
  upgrade works without one.
- What can be detected is deterministic and lives in
  `shared/scripts/horreo_detect.py` (base, modules, add-ons, drift) and
  `horreo_diagram.py` (the Mermaid diagram). Their tests read the five
  examples: each must give its own manifest back with no drift.
- **An add-on's fingerprint is part of its contract.** If an add-on
  changes the dependencies, files, classes or packages it writes, update
  `horreo_detect.py`, `shared/references/java/detection.md` and the
  add-ons table of `document-architecture`, and run the detector tests.
  A new add-on needs a fingerprint before it can be adopted.
- The architecture test templates of `scaffold-project` are copied into
  `adopt-project` and `verify-architecture`. Change the scaffold ones
  first, then copy them; `tools/tests/test_adopt_templates.py` fails
  while the copies differ.
- A new step of the upgrade path (a Spring Boot or Java release) goes in
  the *Upgrade path* table of `versions.md` and in the skill's reference,
  and is proven on `evals/upgrade-java-spring-boot/legacy-catalog`.

## Adding a base or a language

- **Base:** add it to `catalog/bases.toml`, document the layout and rules
  in `shared/references/<language>/layouts.md`, add its templates and
  architecture test to `scaffold-project` (and the copies), then add a
  section for it to the
  reference of every add-on that lists it in `supported_bases` and of
  every generator, and teach `horreo_detect.py` and `horreo_diagram.py`
  to recognise and draw it. A base
  that modules of a `modular-monolith` may use (`module_bases`) must
  render correctly with the module package passed as `basePackage`.
- **Language:** add it under `[languages]` in `catalog/bases.toml`, create
  `shared/references/<language>/`, and add `references/<language>.md` and
  `assets/<language>/` to each skill. A skill without that reference
  refuses the language, so languages can be rolled out skill by skill.

## Dogfooding

Every skill is proven by using it, not by reading it.

1. Copy the skill folder alone to a temporary directory and work from that
   copy. This proves it is self-contained.
2. Follow `SKILL.md` literally on an example under `examples/`, as an agent
   that knows nothing else would.
3. Each ambiguity, wrong order or missing piece of information is a defect
   in the skill. Fix the skill first, in its own commit, then continue.
4. Run the example's build. Add the example to the matrix in
   `.github/workflows/examples.yml` if it is new.
5. Prove that architecture rules can fail: add a violating class
   temporarily and confirm the build breaks.
6. Cover what the examples do not. When a reference has variants the
   examples skip (the other broker, another base), apply them to a copy
   of an example in a scratch directory and build it. If that is not
   done, say so at the top of the section in the reference instead of
   leaving it implied.

Traps found while dogfooding the add-ons, worth checking in any new
reference:

- A `src/test/resources/application.yaml` replaces the main one in tests;
  put test-only properties on the test class instead.
- Starters do not always bring what the code needs (Jackson comes with the
  web starter, not with the broker starters). Build an example without the
  other add-ons to find out.
- Spring Boot 4 renamed or split several starters. Look the artifact up in
  the `spring-boot-dependencies` POM of the pinned version; do not trust
  the name from memory.
- In a `modular-monolith` every direct sub-package of the application is
  a module for Spring Modulith. Anything project-wide goes in the open
  `shared` module, and code that modules would otherwise each copy (an
  outbox, a relay, a lock configuration) must exist once there: two
  copies would both act on the same table.
- Bean names from `@Bean` methods, JPA entity names and Spring Data
  repository names are global even with fully qualified component names.
  Build two modules with the same class names to find clashes.
- A consumer test must create the publisher's topic itself; otherwise
  the Kafka client logs warnings that look like a broken build.
- Rules that select classes by name suffix (`…Endpoint`, `…Handler`)
  also match shared classes such as `ProblemDetailsHandler`. Scope them
  to the package they are meant for.
- Catalog `status` is per add-on. Flip it to `stable` locally before
  dogfooding (the manifest validator rejects `planned`) and commit the
  change just before the example that uses it.

## Before committing

```bash
python3 tools/sync_shared.py
```

```bash
tools/check.sh
```

Commit in small steps with Conventional Commits: the shared change, the
skill, the example and the catalog status are separate commits.
