<!-- synced from shared/references/conventions.md; do not edit -->
# Conventions

Rules every horreo skill follows, and rules every generated project
follows. Language-specific detail lives in the language folder next to this
file.

## How skills behave

- **Manifest first.** Read and validate `horreo.toml` before anything else.
  A skill that changes what the manifest records (the base, an add-on)
  updates it last; the `generate-*` skills only read it. See
  [manifest.md](manifest.md).
- **Idempotent.** If the manifest says the work is already done, stop and
  say so. Never apply an add-on twice.
- **No improvisation outside the references.** If the manifest's language
  has no `references/<language>.md` in the skill, say that the language is
  not supported yet and stop.
- **Never overwrite the user's code silently.** Create new files freely.
  Before changing an existing file, show the diff and get confirmation.
  Keep changes minimal and local; do not reformat or reorganise code that
  the task does not touch.
- **A confirmation can be given in advance.** When the request already
  answers a question, or says to go ahead without asking, that is the
  confirmation a skill asks for: do not ask again, and say in the summary
  what was taken as confirmed. It is not an answer: what has no default
  and is not in the request is still asked. A document that the request
  names (a plan, a specification) is part of the request: it confirms
  what it says and only that, and the summary says that it was taken as
  the confirmation. A change that destroys data still needs a yes that
  names that change, given in advance or not, and in the request itself,
  not in the document.
- **One green build is enough between skills.** When skills run one
  after another, the build that ended one is the starting build of the
  next.
- **Verify before finishing.** Run the build, the tests and the
  architecture rules. If something fails, fix it or report it plainly. Work
  is never reported as done with a failing build.
- **Short summary.** Finish with three to five short lines of one
  sentence each, and nothing before or after them: what was created,
  what was changed, what the user should look at next. Lists of files or
  packages the user did not ask for stay out. The one exception is a
  project inside a larger repository (below): the blocks for the
  repository root's files follow the summary.
- **A project inside a larger repository.** The project root is the
  folder of `horreo.toml`. When it is not the root of its git
  repository (`git rev-parse --show-toplevel`, run in the project root,
  names a folder above it), the project is one of several in one
  repository, a monorepo, and:
  - The skill works inside the project folder. What belongs to the
    repository root (`.github/`, a `compose.yaml` that runs several
    projects, the files of other projects) is never written: the skill
    may read it, and gives the blocks to add to it after its summary,
    naming the file each goes in. The skill does not change the git
    index either (no `git update-index`).
  - The one exception is the build files the project inherits from the
    root, such as a parent build file and the build wrapper's settings:
    a version, a build setting or the module of a new project goes where
    the repository already keeps it, even at the root, with its diff shown. The language's
    `versions.md` says how (*Inside a larger repository*).
  - Without git, when git cannot be run, or when both folders are the
    same, the project is on its own and everything is as above. When a
    skill depends on the difference, it says which case it found when
    it asks for its inputs, so the user can correct it.

## Generated projects

### Structure

- The base decides where code lives and which dependencies are allowed.
  The layout for each base is in the language folder (`layouts.md`).
- Architecture rules are executable tests generated from the base and the
  add-ons. An add-on that introduces a rule appends it to the existing
  architecture test rather than creating a second one.

### Domain modelling

- Business rules live in the domain model, not in services that move data
  between anaemic objects. Invariants are enforced inside the aggregate.
- Aggregates reference each other by identity, not by object reference.
- One transaction changes one aggregate. Anything else happens through
  events.
- A **domain event** is a fact inside the service, expressed in domain
  types. An **integration event** is the versioned contract published to
  other services. They are different types, mapped explicitly at the edge.

### Events and messaging

- Integration events use one envelope compatible with the CloudEvents 1.0
  attributes (`id`, `source`, `type`, `specversion`, `time`, `subject`) and
  a versioned payload. The envelope is the same for every broker.
- Delivery is at-least-once. Publishers write to a transactional outbox in
  the same transaction as the state change, and a relay publishes from it.
  Consumers are idempotent, backed by an inbox of processed event ids.
- Event contracts are described in an AsyncAPI document kept next to the
  code.

### HTTP

- APIs are contract-first: the OpenAPI document is the source and the
  server interfaces are generated from it.
- Errors follow RFC 9457 problem details.

### Tests

| What | How |
|---|---|
| Domain | Plain unit tests, no framework |
| Use cases (`hexagonal`) | Unit tests with in-memory fakes of the ports |
| Services (`layered`) and handlers (`vertical-slice`) | With a database, tests against the real one in a container |
| Adapters | Integration tests against the real technology in containers |
| Architecture | Rules generated from the base and the add-ons |

### Quality

- The project builds with no avoidable warnings.
- No dead code, no commented-out code, and no `TODO` without an
  explanation of what is missing and why.
- The project's `README.md` stays true. In particular, the change that
  gives the project its first web server, message listener or scheduled
  job (the outbox relay is one) removes the paragraph that says it starts
  and exits, if it is there.
- Versions are never guessed. They come from the project's own files,
  the `[versions]` table of its manifest or the versions table in the
  language folder, in that order; the language's `versions.md` explains
  it. They are written where the project already keeps its
  versions; for a project whose build inherits from another build file
  in the repository, the language's `versions.md` says where.
