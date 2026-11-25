# 0010. A module of a modular monolith is a small project of its own base

Status: accepted

## Context

The `modular-monolith` base splits one deployable into modules, and the
manifest lets each module choose its internal base (`[[modules]]` in
[0001](0001-composable-bases-and-addons.md)). Three questions follow:

- How are the layouts, the architecture rules and the add-on references,
  which are written for a whole project, reused inside a module?
- Where does code go that belongs to no module, given that Spring Modulith
  treats every direct sub-package of the application as a module?
- How do modules talk to each other without one reaching into another's
  internals, and without the events between them being lost when the
  process stops?

## Decision

**A module is a small project rooted at `<base package>.<module>`.** Its
base's layout, package names and architecture rules apply with the module
package in place of the base package. `scaffold-project` renders the same
templates once per module, so each module gets its own `ArchitectureTest`.
Every add-on reference has a short `modular-monolith` section that says
what is set up once for the project and then defers to the section of the
module's base. No layout or listing is written twice.

**Boundaries are verified by Spring Modulith.** One `ModularityTest` at
the root runs `ApplicationModules.verify()`: no cycles, and a module only
uses what another one exposes.

**The public API of a module is its own package.** Types directly in
`<base package>.<module>` are what other modules may use: interfaces to
call and event records to listen to, written with JDK types. Everything in
sub-packages is internal. In a hexagonal module that API is served and
used by adapters: an inbound adapter implements the interface or listens
to another module's event, and an outbound adapter calls another module's
interface or publishes the module's own events. The domain and the
application ring never see another module.

**Modules talk through that API or through events.** Events are published
with Spring's `ApplicationEventPublisher` and handled with
`@ApplicationModuleListener`: after the publisher's transaction commits,
in a transaction of the listener's own. With the `persistence` add-on the
Spring Modulith event publication registry stores each publication in the
database in the publisher's transaction and marks it complete when the
listener succeeds, so a publication that was not completed can be
resubmitted. This is the outbox of [0006](0006-outbox-inbox-and-at-least-once-delivery.md)
applied inside the process.

**What belongs to no module lives in an open `shared` module.** It holds
cross-cutting configuration and technical building blocks (the handler of
errors no module claims, the transaction helper, the messaging envelope),
never business logic, and it depends on no module.

**Add-ons stay project-wide in the manifest.** `[addons.*]` describes the
project, as in every other base; the add-on skills ask which modules to
apply the capability to. One database, one migration history and one
broker connection serve all modules; each table belongs to exactly one
module and carries its name as a prefix.

**Bean names are fully qualified.** The application class sets
`FullyQualifiedAnnotationBeanNameGenerator`, so two modules may each have
a `UseCaseConfiguration` or a `ProblemDetailsHandler`, exactly as two
separate projects would.

## Consequences

- The verified layouts, rules and listings of `layered`, `hexagonal` and
  `vertical-slice` are reused unchanged; a fix to one of them reaches the
  modules too.
- A project has one architecture test per module plus `ModularityTest`,
  instead of a single `ArchitectureTest`.
- A module can later become a service: its package already has the shape
  of a project, its API is explicit and its tables are its own.
- The manifest does not record which module uses which add-on. Recording
  it would need per-module add-on tables and a new manifest schema; it can
  be added if a skill ever needs to know.
- JPA entity names and Spring Data repository names are still global and
  must be unique across modules.

## Alternatives considered

- **Separate layouts and add-on sections for modules.** Every base and
  every add-on would be documented, and verified, twice.
- **Named interfaces (`@NamedInterface`) for the module API.** More
  flexible, but it needs a Spring Modulith annotation on each exposed
  package and lets the API spread over several packages. The module's own
  package is a rule that needs no annotation.
- **Plain `@EventListener` between modules.** The listener would run
  inside the publisher's transaction, so a failing listener would roll
  back the publisher and the modules would stay coupled in time.
- **A message broker between modules.** That is the right tool between
  services; inside one process it adds an external dependency for
  something the database already guarantees.
