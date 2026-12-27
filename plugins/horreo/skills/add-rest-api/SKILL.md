---
name: add-rest-api
description: Add a contract-first HTTP REST API to an existing horreo project. Use when the user wants REST endpoints, an OpenAPI or Swagger contract, controllers generated from OpenAPI, API-first design, or consistent HTTP errors with RFC 9457 problem details (ProblemDetail). Writes the OpenAPI document, generates the server interfaces at build time, implements them in controllers or a REST adapter that call the existing services or use cases, and adds web tests. Requires a horreo.toml manifest.
license: Apache-2.0
metadata:
  version: "0.1.0"
---

# Add a REST API

Adds an HTTP API whose source of truth is an OpenAPI document: the build
generates the server interfaces and models from it, hand-written
controllers implement them, and the errors it expects are RFC 9457
problem details. Records the `rest-api` add-on in `horreo.toml`.

`<skill>` stands for this skill's folder; `references/…` is relative to
it. Commands run from the project root.

## When to use / when not to use

Use it the first time a horreo project needs an HTTP API.

Do not use it when:

- There is no `horreo.toml`. Offer `scaffold-project` for a new project or
  `adopt-project` for an existing one.
- `rest-api` is already applied and the user wants one more endpoint. Use
  `generate-endpoint`.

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
   python3 <skill>/scripts/horreo_manifest.py has-addon rest-api
   ```

   Exit code 0 means it is applied. Name `generate-endpoint` as the skill
   that adds one more operation.

   On a modular base (`modular-monolith`) an applied add-on only means
   that its project-wide part is done. Ask which modules still lack the
   capability; if there are any, apply only the per-module part of the
   reference to them and skip the `add-addon` command in *Finish*. Stop
   only when no module is left.
5. Read `stack.language` and `architecture.base` with
   `horreo_manifest.py get`. If `references/<language>.md` does not exist,
   say the language is not supported by this skill yet and stop. If that
   reference has no section for the base, say the base is not supported
   yet and stop. Do not improvise.
6. Run the build as the language reference says. It must pass before
   anything changes.

## Inputs to ask the user

Ask in one round, offering the defaults.

| Input | Default | Notes |
|---|---|---|
| Style | `contract-first` | The only value in the catalog today |
| API title | the project name in words, for example "Orders API" | Goes into the OpenAPI `info` |
| Operations to expose | none | List the existing services or inbound ports and let the user pick; for each, agree the method, path, request and response |
| Modules | every module | Only when the base is modular: the modules that get this capability |

Propose resource-oriented paths (`POST /orders`, `GET /orders/{id}`) and
status codes (201 with `Location` for creation, 404 for a missing
resource, 400 for invalid input, 409 for a rule the request breaks).

If nothing is exposed now, only the infrastructure is added; say that
`generate-endpoint` adds operations later.

## Steps

Load `references/<language>.md` and follow, in order:

1. Its common steps: dependencies, the code generator and the error
   handling.
2. Write the OpenAPI document with the agreed operations. The contract
   comes first: write and show it before any controller code.
3. The section for the manifest's base: where the generated code goes,
   where the controllers live and what they may call.
4. For each operation: the controller method, the mapping of errors to
   problem details, and a web test.
5. The architecture rules of the section, appended to the existing
   architecture test.

On a modular base (`modular-monolith`), the base section of the reference
says what is set up once for the project and what is repeated for each
chosen module; the module's own base decides where its code goes.

## Safety

- Create new files freely. Before changing an existing file (the build
  file, an existing class or test), show the diff and get confirmation.
- Never edit generated code: change the OpenAPI document and rebuild.
- Controllers translate between HTTP and the service or port. Business
  rules stay where they are.
- Do not weaken an architecture rule to make the build pass.

## Verification

Run the full build as the language reference describes. The code is
regenerated from the contract on every build, so a contract that does not
match the controllers fails to compile.

With no operation yet (see the language reference) there are no web
tests: the build must pass with the generator running on the empty
contract and the tests of the error handling and of the architecture
green. Say that the web tests come with the first operation, through
`generate-endpoint`.

The work is finished only when the build passes, including the web tests
when there are operations, and the architecture tests.

## Finish

Record the add-on:

```bash
python3 <skill>/scripts/horreo_manifest.py add-addon rest-api --set style=contract-first
```

Summarise in three to five lines: where the OpenAPI document is, the
operations exposed, where the controllers and the error handler live, and
a suggested next step (for example `generate-endpoint` for the next
operation, or `add-auth` to protect the API).
