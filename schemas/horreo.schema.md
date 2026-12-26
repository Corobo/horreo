# `horreo.toml` manifest specification

Schema version: **1**

`horreo.toml` lives at the root of every project created or adopted with
horreo. It records the decisions the skills need to agree on: the stack, the
architecture and the add-ons already applied. Every skill reads it first and
updates it when it finishes.

The allowed values are not hard-coded here. They come from the catalog
([`bases.toml`](../catalog/bases.toml), [`addons.toml`](../catalog/addons.toml))
and are enforced by `horreo_manifest.py validate`.

## Example

```toml
schema = 1
horreo-version = "0.1.0"

[project]
name = "orders-service"
group = "com.acme"
base-package = "com.acme.orders"

[stack]
language = "java"
java = 25
framework = "spring-boot"
build = "maven"

[architecture]
base = "hexagonal"
naming = "ports-and-adapters"

[addons.rest-api]
style = "contract-first"

[addons.persistence]
database = "postgresql"
migrations = "flyway"

[addons.messaging-publisher]
broker = "kafka"
outbox = true

[addons.cqrs]
```

## Top level

| Key | Type | Required | Description |
|---|---|---|---|
| `schema` | integer | yes | Version of this specification. Must be `1`. |
| `project` | table | yes | Identity of the project. |
| `horreo-version` | string | no | The horreo release the project was created or adopted with, such as `"0.1.0"`. Written by `horreo_manifest.py stamp` and `horreo_detect.py propose`, never by hand. |
| `stack` | table | yes | Language, framework and build tool. |
| `versions` | table | no | Versions the user chose instead of horreo's defaults. |
| `architecture` | table | yes | Base the project is built on. |
| `modules` | array of tables | only for modular bases | Modules of the project. |
| `addons` | table of tables | no | Add-ons applied to the project. |

Unknown keys are rejected at every level, so a typo never passes silently.

## `[project]`

| Key | Type | Required | Rule |
|---|---|---|---|
| `name` | string | yes | Lowercase kebab-case, for example `orders-service`. |
| `group` | string | yes | Lowercase dotted identifier, for example `com.acme`. |
| `base-package` | string | yes | Lowercase dotted package that contains all the code. No segment is a reserved word of Java. |

The reserved words are the keywords of the Java Language Specification
(`case`, `package`, `new`, `_`...) with `true`, `false` and `null`: a
package with one does not compile. The contextual keywords, such as
`record` and `module`, are accepted, as the compiler accepts them. `group`
is not checked against them: it names no package.

## `[stack]`

| Key | Type | Required | Rule |
|---|---|---|---|
| `language` | string | yes | A language from the catalog that is not `planned`. |
| `framework` | string | yes | One of the language's `frameworks`. |
| `build` | string | yes | One of the language's `builds`. |
| *version key* | integer | yes | The key named by the language's `version_key` (`java` for Java), with one of its `versions`. |

## `[versions]`

Optional, and empty in most projects: a component that is not here uses
the version of horreo's tables (`references/java/versions.md` in the
skills). See
[ADR 0027](../docs/adr/0027-a-project-may-choose-its-versions.md).

```toml
[versions]
spring-boot = "4.2.1"
postgres = "17.12-alpine"
```

| Key | Type | Required | Rule |
|---|---|---|---|
| *component* | string | no | One of the language's `components` in the catalog. An exact version or image tag, not a range or a moving tag. The validator checks its form; that it exists, and is not only a line such as `4.4-alpine`, is for the skill that writes it. When the component has a `major`, of that major. |

## `[architecture]`

| Key | Type | Required | Rule |
|---|---|---|---|
| `base` | string | yes | A base from the catalog that is not `planned` and supports the language. |
| `naming` | string | no | Only for bases with naming variants (`hexagonal`). Defaults to the base's `default_naming`. |

## `[[modules]]`

Required, with at least one entry, when the base declares `module_bases`
(`modular-monolith`). Not allowed otherwise.

| Key | Type | Required | Rule |
|---|---|---|---|
| `name` | string | yes | Lowercase letters and digits; it becomes a package name, so not a reserved word of Java. Unique. |
| `base` | string | yes | One of the `module_bases` of the project's base. |
| `naming` | string | no | Same rule as `[architecture].naming`, applied to the module's base. |

```toml
[architecture]
base = "modular-monolith"

[[modules]]
name = "orders"
base = "hexagonal"

[[modules]]
name = "payments"
base = "layered"
```

## `[addons.<name>]`

One table per applied add-on. The table may be empty. For each add-on:

- it exists in the catalog and is not `planned`
- the project's base is in its `supported_bases`
- the project's language is in its `supported_languages`
- every add-on in its `requires` is also in the manifest
- no add-on in its `conflicts` is in the manifest
- every key is one of its `options`, with an allowed value or the right type
  (and the right format, for `event-type`)
- every option without a default is present

Options left out take the default from the catalog. The exception is
`event-type`: without it, the types the project already publishes decide,
and the default only when there are none.

## Reading and updating

Skills use `horreo_manifest.py`, bundled in their `scripts/` folder, rather
than editing the file freehand:

| Command | Purpose |
|---|---|
| `validate` | Check the manifest against the catalog. |
| `get <key>` | Print one value, for example `architecture.base`. |
| `has-addon <name>` | Exit `0` if the add-on is already applied, `1` if not. |
| `addons` | List the applied add-ons, each after the ones it requires. |
| `add-addon <name> [--set key=value]` | Append the add-on's table. |
| `stamp` | Record the horreo release in `horreo-version`. |

`add-addon` appends text, so existing content and comments are preserved,
and it writes nothing unless the resulting manifest is valid.

`stamp` writes `horreo-version` right after `schema` when the manifest
has none, with the release of the script that runs it; a recorded
release is never changed. `scaffold-project` stamps the manifest it
writes, and the proposal of `adopt-project` already carries the key.
Other skills, `add-addon` included, leave it alone, so it keeps telling
which release produced the base and its conventions: what a later
upgrade has to bring up to date. Raising it is that upgrade's job.
Manifests without it are still valid.

## Versioning

`schema` changes only when an existing manifest would stop being valid or
would change meaning. A manifest whose project could never compile, such as
one with a reserved word in its base package, does not count: refusing it
does not bump it. New bases, add-ons and options are catalog changes and
do not bump it.
