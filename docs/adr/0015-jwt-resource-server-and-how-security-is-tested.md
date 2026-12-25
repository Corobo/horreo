# 0015. The API is a JWT resource server, and security is tested at two levels

Status: accepted. [ADR 0034](0034-who-may-call-and-who-is-calling.md)
extends it: an operation can be open, and the audience is checked.

## Context

The `auth` add-on secures the HTTP API of a project created with
`rest-api`. It had to settle what is secured and where the rules live in
each base, how errors look, how the identity provider runs locally, and
how a project proves its security works without a shared environment.

## Decision

**Stateless OAuth2 resource server.** Every request to the API carries a
bearer JWT, validated against the issuer configured in
`spring.security.oauth2.resourceserver.jwt.issuer-uri` (with
`jwk-set-uri` added where the keys are reached at another address, as in
compose). No sessions, no CSRF protection (there is no cookie to steal),
and the health probes are the only public paths.

**Roles come from the token; each operation states the role it needs.**
The realm roles in Keycloak's `realm_access.roles` claim become
`ROLE_<role>` authorities. An operation restricted to a role carries
`@PreAuthorize("hasRole('<role>')")` on its method in the inbound HTTP
adapter (controller, REST adapter or `<Feature>Endpoint`), next to the
mapping it protects. Use cases stay free of security: in `hexagonal` the
application ring never sees Spring Security.

**One security configuration per project.** The filter chain, the role
mapping and the error handlers exist once: in the configuration package,
or in `shared.security` for `vertical-slice` and `modular-monolith`. A
module contributes only its annotations and its contract.

**Errors are problem details.** A missing or invalid token answers 401
and a missing role 403, both as RFC 9457 bodies, keeping the
`WWW-Authenticate` header of the bearer token handlers.

**The contract says it.** Each OpenAPI document declares a `bearerAuth`
scheme, requires it globally, and lists the 401 (and 403 where a role is
needed) responses of each operation.

**Keycloak with an imported realm.** One realm file with obviously local
users, passwords and a public client is the single source for the tests
and for compose. It is for development only, and says so.

**Two levels of tests.**

| Level | How |
|---|---|
| Web slice tests | `spring-security-test`'s `jwt()` request post-processor, with the authorities the operation needs; the security configuration is imported into the slice so 401 and 403 are asserted too |
| End-to-end test | Keycloak in a container with the same realm; real tokens obtained with the password grant of the test client, sent to the running application |

Only the end-to-end tests start Keycloak; the other integration tests
keep their startup time, because the decoder resolves the issuer on the
first token it validates.

## Consequences

- Authorisation is visible where the endpoint is written, and reviewed
  with it.
- Method security needs class-based proxies
  (`@EnableMethodSecurity(proxyTargetClass = true)`): a controller whose
  mappings come from a generated interface would otherwise be proxied by
  interface in a web slice test and lose its mappings.
- The password grant is deprecated in OAuth 2.1. It is used only by the
  local test client, never by the service itself.

## Alternatives considered

- **URL rules in the filter chain** (`requestMatchers(...).hasRole(...)`).
  One place for every rule, but far from the endpoint, and in a modular
  monolith the shared configuration would have to know every module's
  paths.
- **Mocking the `JwtDecoder` in end-to-end tests.** Faster, and proves
  nothing about issuer, signature or claim mapping.
- **`testcontainers-keycloak`.** Convenient, but brings the Keycloak
  admin client and its dependencies for what a generic container and the
  realm import already do.
