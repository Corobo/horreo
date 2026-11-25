# 0013. Delivery skills read the manifest and never change it

Status: accepted

## Context

Two skills prepare a project to be run and shipped rather than adding to
its architecture: `add-container-setup` (a container image and a
`compose.yaml` for local development) and `add-github-actions` (a
continuous integration workflow). Two questions had to be answered before
writing them.

- Should they be add-ons, recorded in `horreo.toml` and in the catalog
  like `persistence`?
- What they write depends on the add-ons: compose needs PostgreSQL with
  `persistence`, a broker with the messaging add-ons, Keycloak with
  `auth` and a collector with `observability`. Add-ons can be applied
  before or after these skills.

## Decision

**Delivery skills follow the generators ([0012](0012-generators-follow-the-manifest.md)):
they read the manifest and never write it.** They are not in the catalog.
The files they create (`Dockerfile`, `compose.yaml`, the workflow) are
the record that they ran; idempotency is "the file already exists".

**One listing per service, in a shared reference.** The compose block of
every backing service, and the environment the application needs to
reach it, live in `shared/references/java/compose.md`, synced into each
skill that may write them. A second run of `add-container-setup`
compares `compose.yaml` with the manifest and proposes the services that
are missing.

**Both orders work.** `add-container-setup` writes the services for the
add-ons already applied. An add-on applied later (`add-auth`,
`add-observability`, a messaging add-on) adds its own service to
`compose.yaml` if the file exists, from the same reference, and says so;
if it does not exist, nothing is written and the add-on's summary names
`add-container-setup`.

## Consequences

- The manifest keeps describing structure only. Whether a project has a
  `Dockerfile` is visible in the project itself.
- A user can delete or rewrite `compose.yaml` without leaving the
  manifest wrong.
- Every service block is written once, so the Keycloak or PostgreSQL
  service an add-on adds is the same one `add-container-setup` writes.

## Alternatives considered

- **Delivery add-ons in the catalog** (`[addons.container]`). Skills
  could ask the manifest whether compose exists, but the answer goes
  stale as soon as the file is edited, and the manifest schema would mix
  architecture with tooling.
- **Only `add-container-setup` writes compose.** Simpler ownership, but
  an add-on applied later would leave compose silently incomplete until
  the user remembered to run the skill again.
