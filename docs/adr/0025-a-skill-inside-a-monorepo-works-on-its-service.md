# 0025. A skill inside a monorepo works on its service and leaves the root to the root

Status: accepted. [ADR 0026](0026-scaffold-generates-a-child-of-the-parent-pom.md)
changes what it says about `scaffold-project`.

## Context

A team may keep several horreo services in one git repository, each in
its own folder with its own `horreo.toml` (`services/orders-service/`),
and share at the root what joins them: a parent POM, the Maven
wrapper, `.github/workflows/`, a `compose.yaml` that runs everything,
a folder of contracts.

Two exploratory runs generated two services into such a repository
with the skills as they were. The services built, but:

- `add-github-actions` wrote `.github/` inside each service, where
  GitHub never reads it.
- `add-container-setup` gave each service its own `compose.yaml` with
  its own Kafka and PostgreSQL on host port `8080`: two services could
  neither run together nor talk.
- `horreo_detect.py` blocked on a service whose `pom.xml` inherits from
  a parent POM at the root, and `horreo_manifest.py` failed from any
  folder but the service's own.
- The consumer invented the publisher's event contract, type string
  included, because no skill said where to read it.
- A verification tag, `<project>:ci`, replaced and then removed an image
  of another project on the same machine.

## Decision

Horreo does not generate or describe a monorepo. What joins the
services is written by hand by whoever sets the repository up. A skill
run on a service that lives there behaves well:

- **How it knows.** The project root is the folder of `horreo.toml`.
  When `git rev-parse --show-toplevel` names another folder, the project
  is inside a larger repository. Without git, when git cannot be run, or
  when both are the same, nothing changes.
- **It works on its service.** Files of the repository root are read,
  never written. `add-github-actions` writes nothing and gives a
  workflow of the service's own for the root, filtered by `paths`, and
  the Dependabot entries for its folder. `add-container-setup` writes
  the service's `Dockerfile` (built from the root when the build needs
  the parent POM, with a `Dockerfile.dockerignore` next to it) and gives
  the blocks for the root `compose.yaml`: the application under its own
  name, its own database, one broker, a host port that is not taken.
  Neither changes the git index.
- **Except the build files it inherits.** A version goes where the
  project already keeps its versions: with a local parent POM that
  manages them, in the parent, and the service declares the dependency
  without one. A setting for `.mvn/` goes in the folder Maven uses. A
  service without a wrapper of its own uses the nearest one above. The
  rule is written once, in the shared `versions.md`, and the four
  listings that pin a version point to it.
- **The consumer reads the publisher's contract**: its AsyncAPI
  document by path, or the contract as the user states it, or a sample
  message. With none, it asks and stops.
- **The scripts find the manifest** upward from the current folder, up
  to the repository root (outside a git repository, only in the current
  folder); with none above and some below, they list them.
  `horreo_detect.py` follows local parent POMs by `relativePath` and
  calls a parent that is not on disk, is not valid XML or closes a cycle
  a blocker.
- Verification images are tagged `horreo-verify/<project>:<timestamp>`
  and only that tag is removed.

`scaffold-project` is unchanged: it still generates a complete project.
Making it a child of the repository's parent POM is a manual step.

## What was verified

A local repository with a hand-written root (parent POM, wrapper,
`compose.yaml`, a workflow) and two services generated cold, one skill
per step: a hexagonal Kafka publisher with its own wrapper and a
vertical-slice Kafka consumer that uses the root's. Both were made
children of the parent POM by hand before their add-ons. Rebuilt from
their folders: 26 and 17 tests, no warnings. The versions the add-ons
added went to the parent. The consumer's contract matches the
publisher's in channel, type and field types. Both images built from
the root. The blocks the skills gave, pasted into the root
`compose.yaml`, started the system, and an event published by one
service was consumed by the other. A service that is the root of its
own repository still gets `compose.yaml` and `.github/workflows/ci.yml`.

Verified later: the collector in a root `compose.yaml`, and there, with
blocks written by hand, three services without a local parent, two of
them on one Keycloak.

Not verified: the workflows and Dependabot on GitHub; RabbitMQ in a root
`compose.yaml`; a `modular-monolith` service. The examples of this
repository are themselves inside a larger repository by this rule; the
automated evaluations (`evals/automated`) copy them out first; a
manual case run on an example in place finds it nested.

## Alternatives

- **A workspace skill with a manifest of its own** that would generate
  and keep the root files. Rejected by the owner: it turned horreo into
  a monorepo generator, which it is not.
- **A double mode in every skill**, with a full monorepo variant of each
  listing. Rejected: most skills need nothing, and the few root files
  are better given than written by a skill that does not own them.
