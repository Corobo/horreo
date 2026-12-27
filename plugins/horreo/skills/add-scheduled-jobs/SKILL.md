---
name: add-scheduled-jobs
description: Add scheduled jobs that run safely on several instances to an existing horreo project. Use when the user wants a cron job, a periodic or recurring task, a batch process on a timer, @Scheduled methods, a distributed lock so a job runs on only one instance, or ShedLock. Puts each job in its own scheduling adapter that calls a use case or service, guards it with a ShedLock lock stored in the database, and makes its schedule configurable. Requires the persistence add-on and a horreo.toml manifest.
license: Apache-2.0
metadata:
  version: "0.1.0"
---

# Add scheduled jobs

Adds scheduling with a distributed lock, so that a job runs on one
instance at a time even when the service is scaled out, and creates the
jobs the user asks for. A job is a thin trigger: the work it starts is a
use case or a service. Records the `scheduled-jobs` add-on in
`horreo.toml`.

`<skill>` stands for this skill's folder; `references/…` is relative to
it. Commands run from the project root.

## When to use / when not to use

Use it the first time a horreo project needs work that runs on a timer.

Do not use it when:

- There is no `horreo.toml`. Offer `scaffold-project` or `adopt-project`.
- The add-on is applied and the user wants one more job, or the first
  one because it was applied with none. Follow the reference's section on
  a job and the one of the base directly. The lock and the architecture
  rules are already there, and the manifest does not change. On a modular
  base, a module that has no job yet still lacks its rules: see
  precondition 4.
- The work reacts to something that happened. That is an event handler
  (`add-messaging-consumer`), not a job that polls for it.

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
   python3 <skill>/scripts/horreo_manifest.py has-addon scheduled-jobs
   ```

   Exit code 0 means it is applied. One more job, or the first one of a
   project that has none, is not a second application: see *When not to
   use* above.

   On a modular base (`modular-monolith`) an applied add-on only means
   that its project-wide part is done. Ask which modules still lack the
   capability; if there are any, apply only the per-module part of the
   reference to them and skip the `add-addon` command in *Finish*. Stop
   only when no module is left.
5. The lock table needs a database. If `has-addon persistence` fails, say
   that `persistence` is required because ShedLock keeps its locks in a
   table of the project's database, offer to apply `add-persistence`
   first, naming that skill, and stop until it is applied.
6. Read `stack.language` and `architecture.base` with
   `horreo_manifest.py get`. If `references/<language>.md` does not exist,
   say the language is not supported by this skill yet and stop. If that
   reference has no section for the base, say the base is not supported
   yet and stop. Do not improvise.
7. Run the build as the language reference says. It must pass before
   anything changes.

## Inputs to ask the user

Ask in one round, offering the defaults.

| Input | Default | Notes |
|---|---|---|
| Lock | `shedlock` | The only value in the catalog today |
| Jobs | none | For each: what it starts (an existing use case or service, or a new one to agree), whether that is one thing or the same for many independent ones, its schedule (fixed delay or cron) and the longest it may hold the lock |
| Modules | every module | Only when the base is modular: the modules that get this capability |

A job's work must be safe to run twice, because a lock that expires on a
slow run lets another instance start. Check that with the user for each
job.

## Steps

Load `references/<language>.md` and follow, in order:

1. Its common steps: the lock set-up (skipped if already present) and the
   configuration.
2. The section for the manifest's base: where jobs live and what they may
   call.
3. For each job: the job class, its configurable schedule, its test, and
   the entry that keeps it from running on its own in the integration
   tests. With no jobs yet, the reference says what waits for the first.
4. The architecture rules of the section, appended to the existing
   architecture test.

On a modular base (`modular-monolith`), the base section of the reference
says what is set up once for the project and what is repeated for each
chosen module; the module's own base decides where its code goes.

## Safety

- Create new files freely. Before changing an existing file (the build
  file, configuration, existing classes or tests), show the diff and get
  confirmation.
- A job holds no business logic: it calls one use case or service, once,
  or once for each of many independent things.
- Do not weaken an architecture rule to make the build pass.

## Verification

Run the full build as the language reference describes. The work is
finished only when it passes, including the job tests and the
architecture tests.

## Finish

Record the add-on:

```bash
python3 <skill>/scripts/horreo_manifest.py add-addon scheduled-jobs --set lock=shedlock
```

Summarise in three to five lines: the jobs added with their schedule and
lock, where they live, the properties that change their schedule, and a
suggested next step.
