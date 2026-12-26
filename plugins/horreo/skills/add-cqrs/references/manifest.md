<!-- synced from shared/references/manifest.md; do not edit -->
# Working with `horreo.toml`

`horreo.toml` sits at the project root and records the stack, the
architecture and the add-ons already applied. Skills read it first, and
those that change what it records update it last.

## Shape

```toml
schema = 1

[project]
name = "orders-service"          # lowercase kebab-case
group = "com.acme"               # lowercase dotted identifier
base-package = "com.acme.orders" # package that contains all the code

[stack]
language = "java"
java = 25
framework = "spring-boot"
build = "maven"

# only if the user chose versions other than horreo's
# [versions]
# postgres = "17.12-alpine"

[architecture]
base = "hexagonal"               # layered | hexagonal | vertical-slice | modular-monolith
naming = "ports-and-adapters"    # hexagonal only: ports-and-adapters | clean | onion

# modular-monolith only, one entry per module
# [[modules]]
# name = "orders"
# base = "hexagonal"

[addons.persistence]             # one table per applied add-on, possibly empty
database = "postgresql"
```

Allowed values, add-on options, and which add-ons require or exclude each
other are defined in `assets/catalog/bases.toml` and
`assets/catalog/addons.toml` inside this skill.

## With the script

Run from the project root. `<skill>` is this skill's folder. Python 3.11 or
newer is required.

| Task | Command |
|---|---|
| Validate | `python3 <skill>/scripts/horreo_manifest.py validate` |
| Read a value | `python3 <skill>/scripts/horreo_manifest.py get architecture.base` |
| A version the user chose | `python3 <skill>/scripts/horreo_manifest.py get versions.postgres` (exit 1: none, use the default) |
| Is an add-on applied? | `python3 <skill>/scripts/horreo_manifest.py has-addon persistence` (exit 0 yes, 1 no) |
| Applied add-ons, in dependency order | `python3 <skill>/scripts/horreo_manifest.py addons` |
| Order in which to apply new add-ons | `python3 <skill>/scripts/horreo_manifest.py order rest-api messaging-publisher` |
| Record an applied add-on | `python3 <skill>/scripts/horreo_manifest.py add-addon messaging-publisher --set broker=kafka` |
| Record the horreo release | `python3 <skill>/scripts/horreo_manifest.py stamp` |

`validate` exits 0 when the manifest is valid and 1 with one line per
problem otherwise. `order` also prints, on standard error, any add-on it
added because another one requires it. `add-addon` appends the table and
writes nothing unless the resulting manifest is valid. `stamp` adds
`horreo-version`, the horreo release the project was created or adopted
with, right after `schema` when it is missing; it never changes a
recorded one. Do not write that key by hand.

Add `--manifest PATH` when the manifest is not in the current directory.

## Without Python

Do the same checks by reading the files:

1. Open `horreo.toml` and the two catalog files.
2. Check that `[architecture].base` exists in `bases.toml` and its `status`
   is not `planned`; that `naming` is one of the base's `namings`; that
   `[[modules]]` is present only for a base with `module_bases`; that no
   segment of `[project].base-package` and no module's `name` is a
   reserved word of Java: a keyword, `true`, `false` or `null`, but not a
   contextual keyword such as `record`.
3. Each key of `[versions]` is one of the language's `components` in
   `bases.toml`, with an exact version, of its `major` if it has one.
4. For each `[addons.<name>]`: it exists in `addons.toml` and is not
   `planned`; the base is in its `supported_bases`; the language is in its
   `supported_languages`; everything in `requires` is also in the manifest;
   nothing in `conflicts` is; every key is a known option with an allowed
   value; every option without a `default` is present; an `event-type`
   has `{major}`, and `{event-name}` or both `{aggregate}` and `{change}`.
5. To apply several add-ons, apply the ones listed in `requires` first;
   otherwise keep the order in which `addons.toml` lists them
   (structural add-ons such as `cqrs` come first).
6. To record an add-on, append its `[addons.<name>]` table at the end of
   the file with its options, then repeat the checks.
7. Leave `horreo-version` as it is: without the script the release is
   not recorded.

State in the final summary that the manifest was checked by hand.
