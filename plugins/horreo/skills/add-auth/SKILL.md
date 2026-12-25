---
name: add-auth
description: Secure the HTTP API of an existing horreo project with OAuth2 and JWT. Use when the user wants authentication or authorisation, a resource server, bearer tokens, JWT validation, Spring Security, roles per endpoint, Keycloak, OpenID Connect, or 401 and 403 answered as problem details. Validates tokens issued by Keycloak, maps realm roles to authorities, declares the security scheme in the OpenAPI contract, imports a local realm for tests and compose, and tests security with mocked JWTs and with real tokens from Keycloak in a container. Requires a horreo.toml manifest and the rest-api add-on.
license: Apache-2.0
metadata:
  version: "0.1.0"
---

# Add auth

Turns the HTTP API into a stateless OAuth2 resource server: every request
needs a valid JWT issued for this service, operations can require a role
or be open to everybody, and every security error is an RFC 9457 problem
detail. Keycloak with an imported realm
issues the tokens in the tests and in local development. Records the
`auth` add-on in `horreo.toml`. The decisions are in horreo's ADR 0015
and ADR 0034.

`<skill>` stands for this skill's folder; `references/…` is relative to
it. Commands run from the project root.

## When to use / when not to use

Use it when the HTTP API of a horreo project must know who is calling.

Do not use it when:

- There is no `horreo.toml`. Offer `scaffold-project` for a new project or
  `adopt-project` for an existing one.
- The project has no HTTP API yet. Apply `add-rest-api` first: `auth`
  requires it.
- `auth` is already applied and the user wants a role on one more
  operation, or to open one. Change it with its tests as section 5 of
  the reference shows, or let `generate-endpoint` do it for a new operation.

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
   python3 <skill>/scripts/horreo_manifest.py has-addon auth
   ```

   Exit code 0 means it is applied.

   On a modular base (`modular-monolith`) an applied add-on only means
   that its project-wide part is done. Ask which modules still lack the
   capability; if there are any, apply only the per-module part of the
   reference to them and skip the `add-addon` command in *Finish*. Stop
   only when no module is left.
5. Stop if `rest-api` is missing. The reply says that `auth` requires it
   and names `add-rest-api` as the skill to run first:

   ```bash
   python3 <skill>/scripts/horreo_manifest.py has-addon rest-api
   ```

6. Note whether `persistence` and `observability` are applied
   (`has-addon`), and whether `compose.yaml` exists. The reference says
   what changes with each.
7. Read `stack.language` and `architecture.base` with
   `horreo_manifest.py get`. If `references/<language>.md` does not exist,
   say the language is not supported by this skill yet and stop. If that
   reference has no section for the base, say the base is not supported
   yet and stop. Do not improvise.
8. The build must pass before anything changes, so that a failure later
   can be attributed to this skill. Run it as the language reference says.

## Inputs to ask the user

Ask in one round, offering the defaults.

| Input | Default | Notes |
|---|---|---|
| Provider | `keycloak` | The only value in the catalog today |
| Roles | none | Realm roles and the operations each one guards. List the operations found in the contracts; with no roles, every operation needs only a valid token. An operation is open to callers without a token only if the user names it: do not propose it for one that changes data. Roles guard HTTP operations only: if the user names a listener or a job, say that messages and schedules are not secured by this add-on |
| Modules | every module with an API | Only when the base is modular |

The realm, its client and its users are named from the project and the
roles (the reference says how); they are local development values and
the summary says so.

## Steps

Load `references/<language>.md` and follow, in order:

1. Its common steps: dependencies, the issuer and the audience, the security
   configuration with its error handler, and the realm file.
2. The section for the manifest's base: where the security configuration
   lives, where role checks go, the architecture rule.
3. The contract: the security scheme and the 401, 403 and 503 responses
   of the operations.
4. The tests: the existing web tests get a token and the security
   configuration; new tests cover 401 and 403; the end-to-end tests get
   real tokens from Keycloak in a container.
5. Compose: if `compose.yaml` exists, add the Keycloak service from
   [references/java/compose.md](references/java/compose.md). If it does
   not, write nothing and name `add-container-setup` in the summary.

On a modular base, the base section of the reference says what is set up
once for the project and what is repeated for each chosen module.

## Safety

- Create new files freely. Before changing an existing file (the build
  file, the configuration, the contracts, controllers and tests), show
  the diff and get confirmation.
- Never put a real secret, password or client secret in the repository.
  The realm's users and passwords are visibly fake and only for local
  use.
- Do not make a test pass by removing the security from it: give the
  request the token or the role it needs.
- Do not weaken an architecture rule to make the build pass.

## Verification

Run the full build as the language reference describes. It needs a
container runtime for the end-to-end tests with Keycloak; if none is
available, say so and report those tests as not run instead of skipping
them silently.

The work is finished only when the build passes, including the 401
tests (and 403 tests when there are roles), the end-to-end tests with
real tokens and the architecture tests. An API with no operation yet has
no web tests to change; the end-to-end security test still runs.

## Finish

Record the add-on:

```bash
python3 <skill>/scripts/horreo_manifest.py add-addon auth --set provider=keycloak
```

Summarise in three to five lines. The first one says that in a real
deployment the identity provider must issue the service's audience in its
tokens (give the value and `AUTH_AUDIENCE`), or every token is refused.
The others: which operations need a token, which a role and which are
open, the realm file and its local users, how to get a token (`compose.md` has the command), whether compose was updated or
`add-container-setup` is the next step, and that `generate-endpoint`
adds the security of new operations.
