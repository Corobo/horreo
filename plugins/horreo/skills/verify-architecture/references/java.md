# Verifying the architecture of a Java project

How to run the rules, read their output and fix each kind of finding.
Package layouts and the rules of each base are in
[java/layouts.md](java/layouts.md).

`<skill>` below is this skill's folder. Commands run from the project
root.

**Built:** drift and rule violations introduced on purpose into copies of
the examples and fixed by an agent following only this skill: a
controller using a repository and a package outside the base
(`layered`), and an add-on missing from the manifest (`vertical-slice`).
The other kinds of drift in *Fixes* (base, naming, modules, options) are
covered by the detector's tests, not by a run of the skill. Adding a
missing architecture test was only rendered, not built. **Not built yet:** checking that the rules an add-on
appends to `ArchitectureTest` are present; read the add-on's reference
when in doubt.

## Running the rules

The architecture tests run with the normal build:

```bash
./mvnw -B verify
```

To run only them, which is faster and needs no database container:

```bash
./mvnw -B test -Dtest='ArchitectureTest,ModularityTest' -Dsurefire.failIfNoSpecifiedTests=false
```

The class names match in any package, so the `ArchitectureTest` of every
module of a modular monolith runs too. A broken ArchUnit rule prints:

```
Architecture Violation [Priority: MEDIUM] - Rule '…' was violated (2 times):
Field <com.acme.catalog.controller.PriceReportController.products> has type <com.acme.catalog.repository.ProductRepository> in (PriceReportController.java:0)
```

The rule's field name in `ArchitectureTest` (shown in the Surefire
summary, for example `layers_are_only_accessed_from_the_layer_above`)
says which rule it is; each line after the header is one dependency that
breaks it, with the class that holds it. `ModularityTest` failures come
from Spring Modulith and name the modules and the type that crosses the
boundary.

Report the test results first: if the build fails for another reason
(a broken test, a missing database), the architecture rules may not
have run. Say so instead of reporting no violations.

## Fixes

| Finding | Usually right | Fix |
|---|---|---|
| A rule is violated | The rule | Move the dependency to the layer or ring that may hold it: a controller calls a service, not a repository; a use case talks to an outbound port, not to an adapter; a feature uses `shared`, not another feature. When the allowed layer has no method for what the code needs, add one there that does it, and call that. Show the change as a diff |
| A module uses another module's internals (`ModularityTest`) | The rule | Call the other module through an interface in its module package, or listen to its public event (see the `modular-monolith` section of the layouts) |
| `stray packages` | The base | Move each class to the package of its role in the base. Propose a plan, one line per class with its target package; for a large move, suggest doing it in several commits. A class nothing uses is dead code: offer to delete it instead |
| `architecture.base` differs | Depends | Code that follows another base consistently means the manifest is wrong: change `[architecture]`, then run step 2. Code that follows no base was adopted with an intended base: the stray packages are the plan |
| `architecture.naming` differs | The code | Change `naming` in the manifest; package names are rarely worth moving |
| `modules.<name>`: in the manifest only | Depends | Create the module package with its `package-info.java` and base packages, or remove the `[[modules]]` entry |
| `modules.<name>`: package only | The manifest | Add a `[[modules]]` entry with the module's base, or move the package into an existing module or into `shared` |
| `addons.<name>`: recorded, but its pieces are not in the code | Depends | Restore the pieces from version control if they were deleted by mistake; if the capability was removed on purpose, remove the `[addons.<name>]` table. Never recreate the pieces from memory: the add-on's skill writes them, and it refuses while the table is there, so remove the table and run the skill |
| `addons.<name>`: in the code, not recorded | The code | Record it with the options the drift line ends with: `python3 <skill>/scripts/horreo_manifest.py add-addon <name> --set <key>=<value> …` |
| `addons.<name>.<option>` differs | The code | Correct the value in the manifest, unless the user says the code is the one to change |
| No architecture test | The base | Add it as below |

After changing the manifest, validate it:

```bash
python3 <skill>/scripts/horreo_manifest.py validate
```

## Adding a missing architecture test

1. If `pom.xml` has no `archunit-junit5`, add the property
   `<archunit.version>1.5.1</archunit.version>` (the version is in
   [java/versions.md](java/versions.md)) and the dependency with `test`
   scope and `<version>${archunit.version}</version>`. If `pom.xml`
   inherits from a parent POM in the repository, the property and the
   version go there instead (*Inside a larger repository* in
   [java/versions.md](java/versions.md)).
2. Render the base's test:

   ```bash
   python3 <skill>/scripts/render.py <skill>/assets/java/architecture/<base> . --manifest horreo.toml
   ```

   For `hexagonal`, add
   `--vars-file <skill>/assets/java/hexagonal-namings.toml:<naming>`. For
   a `modular-monolith`, render `modular-monolith` (it writes
   `ModularityTest`, which refers to a class named `Application`: change
   it if the application class has another name) and then each module's
   base with `--var basePackage=<base package>.<module>`.
3. Run the rules. Violations found now are findings like any other.

The rules use `allowEmptyShould(true)`, so they pass on packages that
have no classes. Only the `vertical-slice` test also requires every class
to be in a package of the base; in `layered` and `hexagonal` a class
outside the base's packages breaks no rule, so a green build is not
proof. That is what the `stray packages` check covers.

## Without Python

Compare by hand: the packages under the base package (`find
src/main/java -name '*.java'`) against the base's table in
[java/layouts.md](java/layouts.md); the dependencies in `pom.xml` and
the class names against the add-ons in the manifest, with the tables in
[java/detection.md](java/detection.md); then run the rules as above.
