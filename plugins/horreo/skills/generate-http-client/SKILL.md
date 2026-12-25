---
name: generate-http-client
description: Generate a call to another service over HTTP in an existing horreo project. Use when the user wants the service to call, query, ask or send something to another API, microservice, REST endpoint or third-party system and use its answer, for example "ask the loyalty service for the customer's discount", "call the payments API to charge the order" or "read the exchange rate from the bank's REST API". Writes the outbound port and its adapter (or the client class of a layered or vertical slice project) with Spring's RestClient, the address and the timeouts as configuration, errors the use case can decide on (not found, refused, unavailable), the architecture rule and tests against a stub server, and says how to call it without holding a transaction open. Requires a horreo.toml manifest.
license: Apache-2.0
metadata:
  version: "0.1.0"
---

# Generate HTTP client

Makes the project call one operation of another system over HTTP: what
the project asks for in its own words, the class that speaks HTTP, its
configuration, its errors and its tests. The manifest is read, never
changed.

`<skill>` stands for this skill's folder; `references/…` and `assets/…`
are relative to it. Commands run from the project root.

## When to use / when not to use

Use it when a use case needs an answer from another system now, or must
tell it something and know whether it was accepted.

Do not use it when:

- There is no `horreo.toml`. Offer `scaffold-project` for a new project or
  `adopt-project` for an existing one.
- The project is the one that must answer. Use `generate-endpoint`.
- The other system only has to know that something happened. An event does
  not fail when that system is down: `generate-domain-event`.
- The project reads the same data of another service all the time, and
  that service publishes its changes. A local copy does not depend on it
  being up: `add-projections`. Say so, and let the user choose.
- The other side is a module of the same modular monolith. That is a call
  to its public API, described in the layouts reference, not HTTP.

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

4. Read `stack.language` and `architecture.base` with
   `horreo_manifest.py get`. If `references/<language>.md` does not exist,
   say the language is not supported by this skill yet and stop. If that
   reference has no section for the base, say the base is not supported
   yet and stop. Do not improvise.
5. Check the add-ons that shape the result:

   ```bash
   python3 <skill>/scripts/horreo_manifest.py has-addon rest-api
   ```

   Do the same for `persistence`, `observability` and `auth`. None is
   required. Exit code 1 means the add-on is not applied: without
   `rest-api` there is no rule to change and no HTTP error to map,
   without `persistence` there is no transaction to keep apart.
6. The build must pass before anything changes. Run it as the language
   reference says.

## Inputs to ask the user

Ask in one round. The operation belongs to the other system: its path,
its parameters, its statuses and its fields come from its contract, never
from a guess. The contract is an OpenAPI document given as a path (in the
same repository or anywhere the user can point to), the operation as the
user states it, or a sample request and answer. If the request gives none
of them, ask for the path to the document and stop until you have it.

| Input | Default | Notes |
|---|---|---|
| The system | none | A short name for it (`loyalty`), which names the classes and the configuration |
| The operation | none | From the contract: method, path, parameters, answers |
| What the project needs of it | none | In the project's words. Only those fields are read |
| Which refusals mean something | 404 on a read: "there is none" | A status the use case must tell from the others, for example a 409 |
| Timeouts | 2 s to connect, 5 s for the whole answer | Less if a person is waiting and the system is quick |
| Credentials | none | None, a fixed key in a header, read from the environment, or the token of the caller |
| Module | none | Only when the base is modular |

With `auth` applied, also ask whether the other service expects the
token of the caller. If it does, find out what reaches the call. The
token exists only while an HTTP operation that requires one is being
answered: if a listener, a job or an operation open to everybody (one
that needs no token) reaches the call, say so and stop; for an open
operation, offer to require a token on it. Without `auth` there is no
token to forward: if the other service expects it, name `add-auth` and
stop, unless the user wants the call without it. OAuth 2.0 credentials
of the service itself are not built.

Stop if the project already calls that operation: say where. If it calls
another operation of the same system, add to the class that exists.

## Steps

Load `references/<language>.md` and follow its common conventions and the
section for the manifest's base, in this order:

1. **What the project asks for**: the port or the class's public method,
   with its result and its exceptions, in the project's words.
2. **The dependency and the configuration**: the address from an
   environment variable, and both timeouts.
3. **The class that calls**: one attempt, no redirects, the answer
   limited in time and size, only the fields the project needs, and every
   failure turned into one of the exceptions of step 1.
4. **The architecture rule**: where the HTTP client may be used, and
   nothing more. If the project has the rule of `add-rest-api`, it needs
   one change: show it as a diff, with the reason, and wait for the
   confirmation.
5. **Tests** against a stub server on the machine: the good answer, each
   status that means something, a failure, an answer that does not end
   and one that cannot be read.
6. **The use case**, only if the user named one: the call goes outside
   any transaction. One that exists is split as the reference's section on
   transactions says, and the tests of the whole application that reach it
   get a replacement for the other system. If it does not exist, name
   `generate-use-case` and give the split of the reference's section on
   transactions with it.

## Safety

- `pom.xml`, `application.yaml`, `ArchitectureTest`, the error handler,
  the contract of the project's own API and any existing use case are
  existing files. Show the diffs and get confirmation.
- The rule of `ArchitectureTest` opens for the package (or class name)
  of the clients and for the HTTP client alone. Never remove it, and do
  not open it for a whole ring.
- Never call inside a transaction, and never add a retry on your own. The
  reference says when a caller may repeat a call.
- Never write a credential in a file, a test or a message of an
  exception, and never put the other system's answer in a message.
- Forward the token of the caller only when the user said that this
  system expects it, and never to a system of somebody else: whoever
  holds the token can use it as the caller. Never store it, and never
  send the call without it when there is no caller.
- Do not call the real system to try the client. The tests use the stub.

## Verification

Run the full build as the language reference describes. The tests of the
client need no container; the rest of the build may.

The work is finished only when the build passes, including the tests of
the client and the architecture tests.

## Finish

The manifest is not changed. Summarise in three to five lines: what the
project can now ask and of which system, the variable that holds its
address in each environment and the timeouts, what happens when the
system refuses or does not answer, the change to the architecture rule if
there was one, and the next step: `generate-use-case` if nothing calls it
yet, or `generate-endpoint` if the use case is to be reachable over HTTP. If
the client sends the token of the caller, say also that the identity
provider must issue it with the audience of both services, or the other
one refuses it.
