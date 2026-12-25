# Add-on `auth`

The HTTP API becomes an OAuth2 resource server: a request carries a
JWT issued by the identity provider for this service, the service validates it on its
own, and each operation checks the roles it needs. Keycloak, with a
realm imported from the project, is the provider for local development
and tests ([ADR 0015](../../adr/0015-jwt-resource-server-and-how-security-is-tested.md),
[ADR 0034](../../adr/0034-who-may-call-and-who-is-calling.md)).

```mermaid
sequenceDiagram
    participant Client
    participant Keycloak
    participant API as Service (resource server)
    Client->>Keycloak: sign in
    Keycloak-->>Client: JWT with realm roles
    Client->>API: request with Bearer JWT
    API->>Keycloak: fetch signing keys (once, cached)
    API->>API: validate the token and its audience, map roles to ROLE_x
    alt valid token and role
        API-->>Client: 2xx
    else no or invalid token
        API-->>Client: 401 problem detail
    else missing role
        API-->>Client: 403 problem detail
    else the keys cannot be read
        API-->>Client: 503 problem detail
    end
```

- Stateless, no sessions. `/actuator/health/**` is always public, and an
  operation can be opened to everybody, one by one.
- The token must name the service in its `aud` claim (`AUTH_AUDIENCE`): in
  a real deployment, the identity provider has to issue it.
- `Caller` gives the HTTP side the id of who is calling; use cases receive
  it as a plain value and decide who owns what.
- A client of another service may send it the token of the caller
  ([ADR 0035](../../adr/0035-the-token-of-the-caller-is-forwarded-by-the-client-that-needs-it.md)).
- Roles come from the token's `realm_access.roles`; `@PreAuthorize` sits
  on the controller or endpoint method, never in the domain.
- Tested at two levels: web tests with a mocked JWT, and end-to-end
  tests with real tokens from Keycloak in a container.

## Where it lives

| Base | Security configuration | Role checks |
|---|---|---|
| `hexagonal` | The configuration package | Controller methods in `<inbound adapters>.rest` |
| `layered` | `config` | Controller methods in `controller` |
| `vertical-slice` | `shared.security` | `<Feature>Endpoint` methods |
| `modular-monolith` | Once in `shared.security` | The HTTP adapters of each module |

The realm (users, roles and a client for local use) is in
`src/test/resources/keycloak/`. Rules appended to `ArchitectureTest`
keep Spring Security in the HTTP adapters and the configuration.

## More

- Skill: [add-auth](../../../plugins/horreo/skills/add-auth)
- Example: [java-modular-monolith-shop](../../../examples/java-modular-monolith-shop)
