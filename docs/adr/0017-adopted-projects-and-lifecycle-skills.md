# 0017. An adopted project records only what horreo would have built

Status: accepted

## Context

Three core skills work on a project as a whole instead of adding to it:

- `adopt-project` describes an existing project with a `horreo.toml`, so
  that the `add-*` and `generate-*` skills can work on it.
- `verify-architecture` compares the code with the manifest and reports
  where they have drifted apart.
- `document-architecture` writes the architecture section of the README,
  its diagrams and the project's decision records.

Every other skill trusts the manifest. `has-addon persistence` succeeding
means Flyway, PostgreSQL and the migrations folder are there;
`add-messaging-publisher` assumes nothing sends messages yet. An existing
project may have a database, an HTTP API or Kafka listeners built in
another way: JPA on H2, code-first controllers, listeners without an
inbox. Recording those as add-ons would make the next skill build on
pieces that do not exist.

The skills also need a way to tell what the code is. An agent reading a
project can describe it, but two runs may not agree, and nothing would
show that the description of the verified examples stays right as the
skills change.

## Decision

**An add-on is recorded only when the pieces horreo's own add-on leaves
behind are present** (its fingerprint): the dependencies, the files and
the class or package names its reference writes. A capability built in
another way is reported as *partial*, with what is missing, and is not
recorded. Applying the add-on later builds horreo's version next to it,
and the user decides what to do with the old code.

**A base is recorded only when the packages match it**, or when the user
chooses one for a project whose packages match none. In that case the
manifest states the intended architecture and `verify-architecture`
reports every package that is not where the base expects it.

**Detection is a script.** `horreo_detect.py` reads the build file and
the sources and never runs the build. `detect` prints the evidence,
`propose` prints the manifest it implies and `drift` compares it with an
existing manifest. Its tests read each verified example and expect its
manifest back, so a skill change that moves a fingerprint breaks the
repository's checks.

**Responsibilities:**

| Skill | Manifest | Code |
|---|---|---|
| `adopt-project` | Writes it once, after the user confirms | Adds the base's architecture test when there is none; nothing else |
| `verify-architecture` | Reads it; changes it only for a fix the user picks | Runs the build and its architecture tests; changes nothing unless the user picks a fix |
| `document-architecture` | Reads it | Writes documentation only |

None of the three is in the catalog: they are not capabilities of a
project.

`adopt-project` refuses a stack the catalog does not support, such as an
older Java or Spring Boot, and names `upgrade-java-spring-boot`.

## Consequences

- After adoption, `has-addon` keeps meaning what it means in a scaffolded
  project, so no other skill needs a special case for adopted code.
- A project built before horreo usually adopts with few add-ons and a
  list of partial ones. That list is the plan to converge it, add-on by
  add-on.
- Fingerprints are part of each add-on's contract. Changing what an
  add-on writes may need a change in the detector, and its tests say so.
- The architecture test templates of `scaffold-project` are copied into
  `adopt-project` and `verify-architecture`, which add the test when a
  project has none. A repository test keeps the copies identical.

## Alternatives considered

- **Record what the code does, in whatever shape.** The manifest would
  describe more projects, but `has-addon` would stop being a promise the
  other skills can rely on.
- **Let the agent infer the manifest from reading the code.** No script
  to maintain, but no regression test either, and the result could
  change between runs.
- **Restructure the code during adoption.** Moving packages of a working
  project is a large change the user should plan; adoption only states
  the target and the drift.
