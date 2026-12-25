# Architecture decision records

Each record states the context of a decision, the decision itself, its
consequences and the alternatives that were considered.

| # | Decision |
|---|---|
| [0001](0001-composable-bases-and-addons.md) | Composable bases and add-ons recorded in a manifest |
| [0002](0002-agent-skills-and-claude-code-marketplace.md) | Agent Skills format packaged as a Claude Code marketplace |
| [0003](0003-hybrid-code-generation.md) | Hybrid code generation: templates plus agent |
| [0004](0004-toml-manifest-and-stdlib-python.md) | TOML manifest and standard-library Python scripts |
| [0005](0005-wiring-and-transactions-outside-application.md) | Wiring and transactions outside the application ring |
| [0006](0006-outbox-inbox-and-at-least-once-delivery.md) | Transactional outbox, inbox and at-least-once delivery |
| [0007](0007-cloudevents-envelope.md) | One CloudEvents-compatible envelope for every broker |
| [0008](0008-self-contained-skills.md) | Self-contained skills kept in sync from a single source |
| [0009](0009-ddd-and-event-driven-as-styles.md) | DDD and event-driven architecture are styles, not bases |
| [0010](0010-modules-are-small-projects.md) | A module of a modular monolith is a small project of its own base |
| [0011](0011-vertical-slices-by-use-case.md) | A vertical slice is one use case, and the HTTP contract is shared |
| [0012](0012-generators-follow-the-manifest.md) | Generators follow the manifest and never change it |
| [0013](0013-delivery-skills-read-the-manifest.md) | Delivery skills read the manifest and never change it |
| [0014](0014-container-image-from-a-dockerfile.md) | The container image is built from a multi-stage Dockerfile |
| [0015](0015-jwt-resource-server-and-how-security-is-tested.md) | The API is a JWT resource server, and security is tested at two levels |
| [0016](0016-what-observability-instruments.md) | Traces and metrics over OTLP, structured logs on the console |
| [0017](0017-adopted-projects-and-lifecycle-skills.md) | An adopted project records only what horreo would have built |
| [0018](0018-upgrades-go-one-change-at-a-time.md) | Upgrades change one thing at a time, with recipes, on the JDK of each step |
| [0019](0019-event-sourcing-behind-the-repository-port.md) | Event sourcing lives behind the repository port |
| [0020](0020-sagas-are-orchestrated-over-the-outbox-and-inbox.md) | Sagas are orchestrated by a state machine over the outbox and inbox |
| [0021](0021-removals-load-first-and-lists-are-arrays.md) | A removal loads what it removes, and a list is an array |
| [0022](0022-a-rolling-rename-takes-four-releases.md) | A rename under a rolling release takes four releases |
| [0023](0023-the-application-owns-the-inbox-a-module-its-identity.md) | In a modular monolith the application owns the inbox and the lock; a module owns its identity |
| [0024](0024-create-unless-it-exists-is-one-statement.md) | "Create unless it exists" is one statement, decided by the database |
| [0025](0025-a-skill-inside-a-monorepo-works-on-its-service.md) | A skill inside a monorepo works on its service and leaves the root to the root |
| [0026](0026-scaffold-generates-a-child-of-the-parent-pom.md) | In a repository with a parent POM, scaffold-project generates a child of it |
| [0027](0027-a-project-may-choose-its-versions.md) | A project may choose its versions, and records them in the manifest |
| [0028](0028-a-project-may-choose-the-format-of-its-event-types.md) | A project may choose the format of its event types |
| [0029](0029-simultaneous-changes-are-detected-by-choice.md) | Simultaneous changes of an aggregate are detected by choice |
| [0030](0030-new-aggregates-refuse-simultaneous-changes.md) | New aggregates refuse simultaneous changes unless the user asks otherwise |
| [0031](0031-a-page-is-an-array-too.md) | A page of a list is an array too |
| [0032](0032-calls-to-other-services-are-a-generated-adapter.md) | A call to another service is a generated adapter, made outside transactions |
| [0033](0033-the-model-says-which-values-it-refuses.md) | The model says which values it refuses |
| [0034](0034-who-may-call-and-who-is-calling.md) | An operation can be open, the caller is a plain argument, and a token names its service |
| [0035](0035-the-token-of-the-caller-is-forwarded-by-the-client-that-needs-it.md) | The token of the caller is forwarded by the client that needs it, and only with a caller |
