---
name: generate-endpoint
description: Generate an HTTP endpoint in an existing horreo project, contract first. Use when the user wants to expose a use case over REST, add an API operation, route, path, resource, controller method, or a GET, POST, PUT, PATCH or DELETE endpoint, for example "add an endpoint to cancel an order" or "expose coupons over HTTP". Adds the operation and its schemas to the OpenAPI contract, implements the generated interface in the controller, REST adapter or feature endpoint the project's base expects, maps the errors to RFC 9457 problem details and writes the web test. Requires a horreo.toml manifest with the rest-api add-on.
license: Apache-2.0
metadata:
  version: "0.1.0"
---

# Generate endpoint

Exposes one existing use case as one HTTP operation: the operation in the
OpenAPI contract, the method that implements the generated interface, the
error mapping and the web test. The manifest is read, never changed.

`<skill>` stands for this skill's folder; `references/…` and `assets/…`
are relative to it. Commands run from the project root.

## When to use / when not to use

Use it when a project with the `rest-api` add-on needs one more
operation in its API, when an operation must answer a new error of its
use case, or when its answer must carry one more field.

Do not use it when:

- There is no `horreo.toml`. Offer `scaffold-project` for a new project or
  `adopt-project` for an existing one.
- The project has no `rest-api` add-on. Offer `add-rest-api`: it creates
  the contract, the generator setup and the error handling this skill
  adds to.
- The logic behind the endpoint does not exist. Run `generate-use-case`
  first; an endpoint only translates between HTTP and a use case.

## Preconditions

1. Read [references/conventions.md](references/conventions.md).
2. Check that Python 3.11 or newer is available (`python3 --version`). If
   it is not, read the manifest by hand as described in
   [references/manifest.md](references/manifest.md), and say so in the
   summary.
3. Validate the manifest and stop on any problem:

   ```bash
   python3 <skill>/scripts/horreo_manifest.py validate
   ```

4. Stop if `rest-api` is not applied, and offer `add-rest-api`:

   ```bash
   python3 <skill>/scripts/horreo_manifest.py has-addon rest-api
   ```

   Exit code 0 means it is applied. On a modular base the add-on may be
   applied to the project and still be missing in the module: if the
   module has no contract, offer `add-rest-api` for that module.
5. Read `stack.language` and `architecture.base` with
   `horreo_manifest.py get`. If `references/<language>.md` does not exist,
   say the language is not supported by this skill yet and stop. If that
   reference has no section for the base, say the base is not supported
   yet and stop. Do not improvise.
6. Check `has-addon cqrs`, `has-addon persistence` and `has-addon auth`
   the same way; the reference says what changes with each.
7. The build must pass before anything changes. Run it as the language
   reference says.

## Inputs to ask the user

Ask in one round, offering the defaults the reference derives from the
use case.

| Input | Default | Notes |
|---|---|---|
| Use case | none | The existing use case to expose. If it does not exist, stop and offer `generate-use-case` |
| Module | none | Only when the base is modular |
| Method and path | from the kind of use case, as the reference's table says | Show the proposal; paths are plural nouns |
| Request | the input of the use case | Path parameters, query parameters and body fields, with their constraints |
| Response | the result of the use case | Status code and body. A list is an array in the order of the use case, also when the user asks for it in pages; a removal answers `204` without a body |
| Errors | every exception the use case can raise | The status each one maps to. Removing something that does not exist is `404`, as the reference explains; say so in the proposal |
| Role | none | Only with `auth`: the realm role the operation needs, or nobody: an operation open to callers without a token, only if the user says so. By default, any valid token |

Stop if the contract already has an operation with that method and path,
or with that operation id: say where it is. The exception is an exposed
operation whose use case raises an exception it does not answer yet: add
that error, as *A new error of an existing operation* in the reference
says, and nothing else. Another is a `409` whose body must carry fields
of its own: do what *An error with fields of its own* says, and nothing
else. The last is one more field in the answer: the user says the field,
its type and where its value comes from, and you do what *One more field
in the answer of an existing operation* says, and nothing else. A field
in the request is not an exception: the clients that exist do not send
it, so say that and stop.

Show the operation back as it will appear in the contract and get
confirmation before writing: the contract is what clients depend on.

## Steps

Load `references/<language>.md` and follow its common conventions and the
section for the manifest's base, in this order:

1. **The contract.** Add the operation, its schemas and its error
   responses to the OpenAPI document. This is the source; nothing else is
   written until it is right.
2. **Regenerate** the server interface from the contract, as the
   reference says. The project stops compiling until the new operation
   is implemented; that is intended.
3. **The implementation**, in the class the base gives the operation. It
   maps the request to the use case's input, calls the use case and maps
   the result to the response. No logic.
4. **Errors.** Map every exception the use case raises on purpose to a
   problem detail with the status agreed, where the reference says for
   the base. Reuse a mapping that exists.
5. **Web test.** The success path, each error status, and, when the
   operation takes a body, a required query parameter or constrained
   parameters, a rejected invalid request, with the use case replaced by
   a test double. A `400` that only a malformed id can cause needs no
   test: Spring answers it. The test of a removal also checks that the
   use case was called.
6. **End-to-end test.** If the project has one for this API, extend it or
   add a flow for the new operation, as the reference says.

On a modular base (`modular-monolith`), apply the section of the module's
own base inside the module package, with the differences the reference
lists for modules.

## Safety

- The contract, the controller, the error handler and their tests are
  existing files more often than not. Show the diff of each and get
  confirmation before changing it.
- Never change or remove an existing operation, schema or property to
  fit the new one: clients depend on them. Add; do not edit. What the
  exceptions above write are additions, except the `type` of a problem
  that gains fields.
- Never edit generated sources. Change the contract and regenerate.
- One operation at a time. If the request holds several, ask the inputs
  of all in one round and get each operation confirmed. Then follow
  every step for one, with its web tests and the architecture tests
  green, before adding the next to the contract. The full build runs
  once, after the last.
  If one cannot be finished, stop there: take out what it left half
  written, run the full build for the ones that are done, and say which
  were not written and why.
- No business logic in the endpoint, and no direct use of repositories.
- Do not weaken an architecture rule.

## Verification

Run the full build as the language reference describes. With
`persistence` the end-to-end test needs a container runtime; if none is
available, say so and report those tests as not run.

The work is finished only when the build passes, including the new web
test and the architecture tests.

## Finish

The manifest is not changed. Summarise in three to five lines: the
operation (method, path, statuses), the class that implements it, the
errors mapped, the tests added, and a suggested next step if one
follows, for example the next operation of the same resource.
