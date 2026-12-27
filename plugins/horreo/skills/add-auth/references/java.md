# Auth for Java projects

Spring Security as an OAuth2 resource server validating JWTs, Keycloak
with an imported realm for tests and local development, and security
tests at two levels. Versions come from
[java/versions.md](java/versions.md): declare Spring Boot managed
dependencies without a version. Package layouts are in
[java/layouts.md](java/layouts.md); the compose service is in
[java/compose.md](java/compose.md). The reasoning is in horreo's ADR 0015.

`<base package>` is `project.base-package` from the manifest,
`<base package path>` the same with `/` instead of `.`, `<project>` is
`project.name` and `<security package>` is the package the base section
gives for the security configuration.

Listings leave out the imports of the project's own classes. They use
the shop's `inventory-manager` role and `/stock` operations: use the
project's roles, paths and mock names instead.

## Before you start

Run the build and make sure it passes:

```bash
./mvnw -B verify
```

## 1. Dependencies

Add to the `<dependencies>` of `pom.xml`:

```xml
<dependency>
  <groupId>org.springframework.boot</groupId>
  <artifactId>spring-boot-starter-security-oauth2-resource-server</artifactId>
</dependency>
```

And for the tests:

```xml
<dependency>
  <groupId>org.springframework.boot</groupId>
  <artifactId>spring-boot-starter-security-oauth2-resource-server-test</artifactId>
  <scope>test</scope>
</dependency>
```

The test starter brings `spring-security-test`. Use these two artifacts:
`spring-boot-starter-oauth2-resource-server` still exists in Spring Boot
4 but is deprecated. If `persistence` is not applied, also add
`spring-boot-testcontainers` and `org.testcontainers:testcontainers`
(test scope, managed by Spring Boot) for the Keycloak container.

## 2. Issuer and audience

Add to `src/main/resources/application.yaml`, merging with what is there:

```yaml
spring:
  security:
    oauth2:
      resourceserver:
        jwt:
          issuer-uri: ${AUTH_ISSUER_URI:http://localhost:8180/realms/<project>}
          audiences:
            - ${AUTH_AUDIENCE:<project>} # the token must name this service in its aud claim
```

The default issuer is the Keycloak of compose. The decoder reads the issuer's
metadata on the first token it validates, not at startup, so tests that
send no real token start without Keycloak. Where the signing keys are
reached at another address than the issuer (inside compose), also set
`spring.security.oauth2.resourceserver.jwt.jwk-set-uri`; the issuer is
still checked against the `iss` claim.

**The audience** says which service a token was issued for. Without
`audiences`, Spring Security checks the signature, the dates and the
issuer, so the API would accept a token issued for another service of the
same provider, or an ID token, which is meant for the client that signed
the user in. The variable holds one value. A service that accepts several
has one line for each, and a token needs only one of them.

In a real deployment **the identity provider must put that value in the
`aud` claim of the access tokens, or every token is refused with a 401**.
In Keycloak it is an *Audience* mapper in each client that calls the
service, or in a client scope they share; other providers call it the
identifier of the API. If the provider already issues another value, set
`AUTH_AUDIENCE` to it. Say this in the summary: the tests cannot see it,
because their realm is the project's own.

Keep the value as an element of a list. Defined but empty, which is what
`AUTH_AUDIENCE: ${AUTH_AUDIENCE}` gives in a deployment file when the
variable is missing, it then refuses every token. Written on the same
line as `audiences:`, an empty value would turn the check off without a
trace. So does Spring's own variable,
`SPRING_SECURITY_OAUTH2_RESOURCESERVER_JWT_AUDIENCES`, which replaces the
whole list: never set it empty, and use `AUTH_AUDIENCE` instead.

**A provider other than Keycloak.** The skill sets up Keycloak. What
follows was run against an issuer written for the test, not against a real
provider:

- `AUTH_ISSUER_URI` is the `iss` of the tokens, character by character,
  with the final `/` if it has one. Otherwise every token is answered
  `503`, or `401` with `jwk-set-uri` (run with the final `/` missing).
- The roles are read from `realm_access.roles`, where Keycloak puts them.
  With the roles in another claim the token is valid and every operation
  with a role answers `403`: change the method `realmRoles` of section 3.
- With `jwk-set-uri`, only tokens signed with `RS256` are accepted
  (`ES256` was refused). List the others in
  `spring.security.oauth2.resourceserver.jwt.jws-algorithms`, for example
  `RS256,ES256`. With the issuer alone, `ES256` worked without it.
- A token whose header says `"typ": "at+jwt"` is refused with a `401`.
  Only if the provider issues that type, add this bean to
  `SecurityConfiguration`, with the import of
  `org.springframework.security.oauth2.jwt.JwtTypeValidator`; the issuer,
  the audience and the expiry are still checked. It was also run with a
  Keycloak client set to issue that type:

  ```java
  @Bean
  JwtTypeValidator accessTokenTypes() {
      var types = new JwtTypeValidator(List.of("JWT", "at+jwt", "application/at+jwt"));
      types.setAllowEmpty(true);
      return types;
  }
  ```

## 3. Security configuration

Two classes in `<security package>`. The configuration class is
`public`: the web tests of every package import it.

`SecurityConfiguration.java`:

```java
package <security package>;

import jakarta.servlet.DispatcherType;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;
import org.springframework.security.web.SecurityFilterChain;
import tools.jackson.databind.json.JsonMapper;

/**
 * The HTTP API is a stateless OAuth2 resource server: a request needs a valid JWT unless its operation is listed
 * below as open, roles come from the token and each operation states the role it needs with {@code @PreAuthorize}.
 */
@Configuration(proxyBeanMethods = false)
@EnableMethodSecurity(proxyTargetClass = true)
public class SecurityConfiguration {

    @Bean
    SecurityFilterChain apiSecurity(HttpSecurity http, JsonMapper json) throws Exception {
        var problems = new ProblemDetailsSecurityHandler(json);
        http.authorizeHttpRequests(requests -> requests
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        .requestMatchers("/actuator/health/**").permitAll()
                        .anyRequest().authenticated())
                .oauth2ResourceServer(server -> server
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(rolesFromRealmAccess()))
                        .authenticationEntryPoint(problems)
                        .accessDeniedHandler(problems))
                .addFilterBefore(problems::answerWhenTheKeysCannotBeRead, BearerTokenAuthenticationFilter.class)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .csrf(csrf -> csrf.disable());
        return http.build();
    }

    private static Converter<Jwt, AbstractAuthenticationToken> rolesFromRealmAccess() {
        var converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(SecurityConfiguration::realmRoles);
        return converter;
    }

    private static Collection<GrantedAuthority> realmRoles(Jwt jwt) {
        Map<String, Object> realmAccess = jwt.getClaimAsMap("realm_access");
        if (realmAccess == null || !(realmAccess.get("roles") instanceof List<?> roles)) {
            return List.of();
        }
        return roles.stream().map(role -> (GrantedAuthority) new SimpleGrantedAuthority("ROLE_" + role)).toList();
    }
}
```

- The health probes are public whether or not `observability` is applied
  yet, so the two add-ons work in either order. Nothing else is, unless
  the user opens an operation (section 5).
- CSRF protection is off because no cookie carries the identity; every
  request brings its own token.
- `proxyTargetClass = true` is required. Controllers implement the
  interfaces generated from the contract, and an interface-based proxy
  would hide their mappings: the web slice tests would answer 404.
- The `ERROR` dispatch is how the server writes the answer to a request
  that failed before the API, for example one with a `;` in its path,
  which Spring Security's firewall refuses with a 400. Without that line
  the answer is a 401, also with a valid token. A request from outside
  is never of that type, so nothing is opened.
- The filter answers 503 when a token cannot be checked because the keys
  of its issuer cannot be read. Nobody knows then whether the token is
  valid, and a 401 would send the client for another one in vain.
- The `@Bean` method name `apiSecurity` is global. Keep one filter chain
  in the project.

`ProblemDetailsSecurityHandler.java`, package-private:

```java
package <security package>;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.URI;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.NestedExceptionUtils;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationServiceException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.jwt.JwtDecoderInitializationException;
import org.springframework.security.oauth2.server.resource.web.BearerTokenAuthenticationEntryPoint;
import org.springframework.security.oauth2.server.resource.web.access.BearerTokenAccessDeniedHandler;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import tools.jackson.databind.json.JsonMapper;

/**
 * Answers a missing or invalid token (401) and a missing role (403) as RFC 9457 problem details, keeping the
 * {@code WWW-Authenticate} header that the bearer token handlers set. A token that cannot be checked, because the keys
 * of its issuer cannot be read, is answered 503.
 */
class ProblemDetailsSecurityHandler implements AuthenticationEntryPoint, AccessDeniedHandler {

    private static final Logger log = LoggerFactory.getLogger(ProblemDetailsSecurityHandler.class);

    private final AuthenticationEntryPoint bearerEntryPoint = new BearerTokenAuthenticationEntryPoint();
    private final AccessDeniedHandler bearerAccessDenied = new BearerTokenAccessDeniedHandler();
    private final JsonMapper json;

    ProblemDetailsSecurityHandler(JsonMapper json) {
        this.json = json;
    }

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response, AuthenticationException exception)
            throws IOException, ServletException {
        bearerEntryPoint.commence(request, response, exception);
        write(request, response, HttpStatus.UNAUTHORIZED, "Unauthorized", "A valid bearer token is required.");
    }

    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response, AccessDeniedException exception)
            throws IOException, ServletException {
        bearerAccessDenied.handle(request, response, exception);
        write(request, response, HttpStatus.FORBIDDEN, "Forbidden", "The token does not grant this operation.");
    }

    /** A filter around the validation of the token. What the API itself raises arrives wrapped and is not caught here. */
    void answerWhenTheKeysCannotBeRead(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        try {
            chain.doFilter(request, response);
        } catch (JwtDecoderInitializationException | AuthenticationServiceException exception) {
            log.warn("Answered 503: the keys of the token issuer cannot be read. {}",
                    NestedExceptionUtils.getMostSpecificCause(exception).toString());
            write((HttpServletRequest) request, (HttpServletResponse) response, HttpStatus.SERVICE_UNAVAILABLE,
                    "Service unavailable", "The token cannot be checked now. Try again later.");
        }
    }

    private void write(HttpServletRequest request, HttpServletResponse response, HttpStatus status, String title,
            String detail) throws IOException {
        var problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setTitle(title);
        problem.setInstance(URI.create(request.getRequestURI()));
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        json.writeValue(response.getOutputStream(), problem);
    }
}
```

The first of the two exceptions is what the decoder raises while it has
never read the metadata of the issuer; the second, when it cannot read
the keys: with `jwk-set-uri`, or when it has to read them again. The next
request tries again, so nothing has to be restarted when the issuer is
back. Until then, each request answered `503` writes one `WARN`.

The keys are read again when a token is signed with a key the service does
not know, so the tokens of a new key work at once, and when the ones it
has are five minutes old (measured with a stand-in for the provider, not
with Keycloak). Until one of the two happens, a token signed with a known
key is still accepted, also when the provider has already removed that key
or cannot be reached.

The details never say why a token was rejected; that stays in the logs.
Spring Security 7 adds a `resource_metadata` parameter to the
`WWW-Authenticate` header, so tests check that the header starts with
`Bearer` rather than comparing it whole.

## 4. Realm

Create `src/test/resources/keycloak/<project>-realm.json`. It is the one
realm of the project: the end-to-end tests import it into their
container and compose mounts the same folder. A realm shared by several
services is set up by hand: *One realm for several services* in
[java/compose.md](java/compose.md) says which names change.

- Realm `<project>`, with one realm role per role the user chose.
- A public client `<project>-cli` with direct access grants, so tests and
  `curl` can get a token with a username and password. It exists only
  for local use. Its mapper puts the audience of section 2 in the access
  tokens.
- `scopeMappings` lists the realm roles that client may put in a token:
  every one of the realm. A role that is missing there is not in the
  token, even if the user has it, and its operations answer `403`. A role
  added later goes there too. With `fullScopeAllowed` at its default the
  list is not needed, but Keycloak has deprecated it and writes a `WARN`
  for each token.
- A user `user` with no role, and one user per role, named after the
  role. Each password is the username.

```json
{
  "realm": "<project>",
  "enabled": true,
  "sslRequired": "none",
  "roles": {
    "realm": [
      { "name": "inventory-manager", "description": "May record stock counts." }
    ]
  },
  "clients": [
    {
      "clientId": "<project>-cli",
      "name": "Local development and tests only",
      "enabled": true,
      "publicClient": true,
      "standardFlowEnabled": false,
      "directAccessGrantsEnabled": true,
      "fullScopeAllowed": false,
      "protocolMappers": [
        {
          "name": "audience",
          "protocol": "openid-connect",
          "protocolMapper": "oidc-audience-mapper",
          "config": { "included.custom.audience": "<project>", "access.token.claim": "true" }
        }
      ]
    }
  ],
  "scopeMappings": [
    { "client": "<project>-cli", "roles": ["inventory-manager"] }
  ],
  "users": [
    {
      "username": "user",
      "enabled": true,
      "email": "user@example.com",
      "emailVerified": true,
      "firstName": "Local",
      "lastName": "User",
      "credentials": [{ "type": "password", "value": "user", "temporary": false }]
    },
    {
      "username": "inventory-manager",
      "enabled": true,
      "email": "inventory-manager@example.com",
      "emailVerified": true,
      "firstName": "Local",
      "lastName": "Manager",
      "credentials": [{ "type": "password", "value": "inventory-manager", "temporary": false }],
      "realmRoles": ["inventory-manager"]
    }
  ]
}
```

Keycloak refuses the password grant to a user whose profile is
incomplete: keep the email, the first and last name and
`emailVerified`. With no roles, leave `roles.realm` and the `roles` of
`scopeMappings` empty and keep only `user`.

## 5. Who may call each operation

An operation takes any valid token, unless it needs a role or is open.

### A role

Annotate the operation's method in the controller or endpoint (the class
that implements the generated interface) with:

```java
@Override
@PreAuthorize("hasRole('inventory-manager')")
public ResponseEntity<StockResponse> countStock(String sku, CountStockRequest request) {
```

`PreAuthorize` is `org.springframework.security.access.prepost.PreAuthorize`.
The role check stays on the HTTP side: services, handlers and use cases
never see Spring Security. Do not catch `AccessDeniedException` in an
exception handler: it must reach the security handler of section 3.

Nothing in the build notices an annotation that was forgotten: the
operation still asks for a valid token, but takes any. The test of
section 7 that sends a token without the role is what fails, so write it
for every operation with a role.

### Open to everybody

Only when the user says that an operation needs no token. List it in
`SecurityConfiguration`, one line per operation, with its method and the
path of the contract, before `anyRequest()`:

```java
.requestMatchers("/actuator/health/**").permitAll()
.requestMatchers(HttpMethod.GET, "/stock/{sku}/availability").permitAll()
.anyRequest().authenticated())
```

`HttpMethod` is `org.springframework.http.HttpMethod`. A path parameter
is written as in the contract. Never open a whole prefix with `/**`: the
next operation under it would be open without anyone deciding it. A path
that ends in a parameter has the same effect on a fixed one of the same
shape: `GET /stock/{sku}` also opens `GET /stock/summary`. If the contract
has both, close the fixed one in the line before
(`.requestMatchers(HttpMethod.GET, "/stock/summary").authenticated()`) and
test it without a token.

A request without a token reaches the operation. One **with a token that
is not valid is still answered 401**: Spring Security checks the token
before it looks at whether the operation needs one. A client that calls
an open operation sends no token, or a valid one. Only the method listed
is open: a `HEAD` on the same path is a 401. An operation that calls
another service with the token of the caller cannot be open: a request
without a token has none to forward, and fails with a 500.

### Who is calling

When an operation needs to know who calls it, add this class once, in the
package the base section gives for it, and use it in the controller or
endpoint. The interfaces generated from the contract have no parameter
for the caller, so it is read from the security context:

```java
package <caller package>;

import java.util.UUID;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;

/**
 * Who is calling: the subject of the token of the current request.
 */
public final class Caller {

    private Caller() {
    }

    /** The caller's id. Without a token, or with a subject that is not a UUID, the request is answered 401. */
    public static UUID id() {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof Jwt token && token.getSubject() != null) {
            try {
                return UUID.fromString(token.getSubject());
            } catch (IllegalArgumentException exception) {
                // Without the cause: an exception handler for IllegalArgumentException would match it and answer 400.
                throw new InvalidBearerTokenException("The subject of the token is not a UUID");
            }
        }
        throw new InvalidBearerTokenException("The token has no subject");
    }
}
```

```java
@Override
public ResponseEntity<ReservationResponse> getReservation(UUID id) {
    return ResponseEntity.ok(toResponse(getReservation.get(new GetReservationQuery(id, Caller.id()))));
}
```

- The id goes on as a plain argument: a field of the command or query, or
  a parameter of the service or handler, which never see Spring Security
  or the token. A job or a listener passes the id it has.
- Keycloak's subjects are UUIDs. If the provider's are not (`auth0|…`),
  return the `String`, refuse a blank one the same way, and store it as
  `text`.
- The exception reaches the security handler of section 3, like
  `AccessDeniedException`: do not catch it in an exception handler.
- The subject of a token that a service got for itself is that service,
  not a person.

**Data that has an owner.** A role guards an operation; it does not say
whose data the operation touches. That is a rule of the use case: the
caller's id is part of the query or command, a list is filtered by it, and
something that belongs to someone else is **not found**, with the same
exception as something that does not exist. A 403 would confirm that it
exists. The caller's id comes from the token only: never also from the
body, the path or a parameter, where anyone can write another. An
operation for people who may see everybody's data is another use case,
with its role and without the owner.

```java
return reservations.findById(query.reservationId())
        .filter(reservation -> reservation.customerId().equals(query.customerId()))
        .orElseThrow(() -> new ReservationNotFoundException(query.reservationId()));
```

The test of the use case asks for the data with another id and expects
the not-found exception.

## 6. Contract

In each OpenAPI document, require the scheme for every operation, at the
top level, right after `info`:

```yaml
security:
  - bearerAuth: []
```

add the scheme and the responses to `components` (`Forbidden` only in a
document with an operation that needs a role; keep `ServiceUnavailable`
as it is if the document has it, and if the `503` of a token that cannot
be checked is already there under another name or with another text, use
that response in the operations and do not add a second):

```yaml
components:
  securitySchemes:
    bearerAuth:
      type: http
      scheme: bearer
      bearerFormat: JWT
  responses:
    Unauthorized:
      description: The request has no valid bearer token.
      content:
        application/problem+json:
          schema:
            $ref: '#/components/schemas/Problem'
        application/json:
          schema:
            $ref: '#/components/schemas/Problem'
    Forbidden:
      description: The token does not grant this operation.
      content:
        application/problem+json:
          schema:
            $ref: '#/components/schemas/Problem'
        application/json:
          schema:
            $ref: '#/components/schemas/Problem'
    ServiceUnavailable:
      description: A service this one depends on does not answer.
      content:
        application/problem+json:
          schema:
            $ref: '#/components/schemas/Problem'
        application/json:
          schema:
            $ref: '#/components/schemas/Problem'
```

and list them in each operation's `responses`, in numeric order with the
others: `'401'` and `'503'` on every operation, `'403'` on those that need
a role (the `Problem` schema is the one `add-rest-api` wrote):

```yaml
        '401':
          $ref: '#/components/responses/Unauthorized'
        '403':
          $ref: '#/components/responses/Forbidden'
        '503':
          $ref: '#/components/responses/ServiceUnavailable'
```

An operation open to everybody (section 5) says so itself, and keeps its
`'401'` and `'503'`, which a request that does send a token can get:

```yaml
      operationId: getAvailability
      security: []
```

The three responses list `application/json` next to `application/problem+json`,
as the shared responses of `add-rest-api` do and for the reason its
reference gives. With the generator configuration of `add-rest-api`, and
in a document whose other responses list both media types, this changes
only the Javadoc of the generated interfaces. In an older document, whose
other responses list only `application/problem+json`, add these as they
are and leave the others: if every operation answers a success with a
JSON body, the effect is the same. An operation that answers `204` gains
from it: a request that accepts only `application/json` used to get a
`406`, and now gets its `204`, or the error as a problem (run with
`401`, `403`, `404` and `409`).

## 7. Tests

### Web tests

Every existing web test (`@WebMvcTest`) now runs behind the security
configuration. A slice test does not load it by itself, so without the
import it gets Spring Boot's default security (CSRF on, every POST
answered 403). For each web test class:

1. Import the configuration:

   ```java
   @WebMvcTest(StockController.class)
   @Import(SecurityConfiguration.class)
   class StockControllerTest {
   ```

2. Give every request a token with `.with(jwt())`, and the role where the
   operation needs one:

   ```java
   private static final SimpleGrantedAuthority MANAGER = new SimpleGrantedAuthority("ROLE_inventory-manager");

   @Test
   void recordsACountAndAnswersWithTheStock() {
       …

       assertThat(mvc.put().uri("/stock/MUG-1").with(jwt().authorities(MANAGER))
               .contentType(MediaType.APPLICATION_JSON).content("{\"onHand\": 5}"))
               .hasStatusOk();
   }
   ```

   Only the request changes: the stubbing in place of `…` and the
   assertions of an existing test stay as they are, with the types the
   project has. An existing test of an invalid request (a 400) keeps the role the
   operation needs, so that it still tests validation, not security.

3. Add the security cases: one request without a token per class, and,
   for each operation that needs a role, one with a token without it:

   ```java
   @Test
   void refusesACountWithoutTheManagerRole() {
       assertThat(mvc.put().uri("/stock/MUG-1").with(jwt())
               .contentType(MediaType.APPLICATION_JSON).content("{\"onHand\": 5}"))
               .hasStatus(HttpStatus.FORBIDDEN).hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
       then(countStock).shouldHaveNoInteractions();
   }

   @Test
   void refusesARequestWithoutAToken() {
       var result = mvc.get().uri("/stock/MUG-1").exchange();

       assertThat(result).hasStatus(HttpStatus.UNAUTHORIZED).hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
       assertThat(result.getResponse().getHeader("WWW-Authenticate")).startsWith("Bearer");
   }
   ```

4. An operation that reads the caller gets its own subject: the one of a
   plain `jwt()` is the word `user`, which is not a UUID and is answered
   401. Two tests: the use case receives the id of the token, and a
   subject of another form is not a 500:

   ```java
   @Test
   void readsTheReservationOfTheCaller() {
       var reservation = …;
       given(getReservation.get(new GetReservationQuery(reservation.id(), CALLER))).willReturn(reservation);

       assertThat(mvc.get().uri("/reservations/{id}", reservation.id())
               .with(jwt().jwt(token -> token.subject(CALLER.toString()))))
               .hasStatusOk();
   }

   @Test
   void refusesATokenWhoseSubjectIsNotAnId() {
       assertThat(mvc.get().uri("/reservations/{id}", UUID.randomUUID()).with(jwt()))
               .hasStatus(HttpStatus.UNAUTHORIZED).hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
       then(getReservation).shouldHaveNoInteractions();
   }
   ```

5. An open operation gets a request without a token that is answered. Its
   other tests send none either.

`then(mock).shouldHaveNoInteractions()` uses the mock of the class
(the use case, service or handler) and `org.mockito.BDDMockito.then`.
`jwt()` is a static import from
`org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors`;
`SimpleGrantedAuthority` is in
`org.springframework.security.core.authority`. A `jwt()` without
authorities is a valid token with no role.

### Errors before the API

The test client of the web tests never goes through the server, so it
does not see either of these errors. Create `SecurityErrorsTest` in the
test package of `<security package>`, with a real server, the security
configuration and nothing else: no controller, no container.

```java
package <security package>;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.jackson.autoconfigure.JacksonAutoConfiguration;
import org.springframework.boot.security.autoconfigure.SecurityAutoConfiguration;
import org.springframework.boot.security.autoconfigure.web.servlet.SecurityFilterAutoConfiguration;
import org.springframework.boot.security.autoconfigure.web.servlet.ServletWebSecurityAutoConfiguration;
import org.springframework.boot.security.oauth2.server.resource.autoconfigure.OAuth2ResourceServerAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.tomcat.autoconfigure.servlet.TomcatServletWebServerAutoConfiguration;
import org.springframework.boot.webmvc.autoconfigure.DispatcherServletAutoConfiguration;
import org.springframework.boot.webmvc.autoconfigure.WebMvcAutoConfiguration;
import org.springframework.boot.webmvc.autoconfigure.error.ErrorMvcAutoConfiguration;

/**
 * What a real server answers when a request fails before it reaches the API. Nobody listens at the issuer's address.
 */
@SpringBootTest(classes = SecurityConfiguration.class, webEnvironment = WebEnvironment.RANDOM_PORT,
        properties = "spring.security.oauth2.resourceserver.jwt.issuer-uri=http://localhost:1/realms/nobody")
@ImportAutoConfiguration({JacksonAutoConfiguration.class, TomcatServletWebServerAutoConfiguration.class,
        DispatcherServletAutoConfiguration.class, WebMvcAutoConfiguration.class, ErrorMvcAutoConfiguration.class,
        SecurityAutoConfiguration.class, SecurityFilterAutoConfiguration.class,
        ServletWebSecurityAutoConfiguration.class, OAuth2ResourceServerAutoConfiguration.class})
class SecurityErrorsTest {

    @LocalServerPort
    int port;

    @Test
    void aTokenThatCannotBeCheckedIsNotAnInvalidToken() throws Exception {
        var answer = send(request("/no-such-resource").header("Authorization", "Bearer eyJhbGciOiJSUzI1NiJ9.e30.AA"));

        assertThat(answer.statusCode()).isEqualTo(503);
        assertThat(answer.headers().firstValue("Content-Type")).hasValue("application/problem+json");
        assertThat(answer.headers().firstValue("WWW-Authenticate")).isEmpty();
    }

    @Test
    void aRequestTheServerRefusesKeepsItsStatus() throws Exception {
        assertThat(send(request("/no-such;resource")).statusCode()).isEqualTo(400);
    }

    @Test
    void theErrorPageIsNotOpenToRequests() throws Exception {
        assertThat(send(request("/error")).statusCode()).isEqualTo(401);
    }

    private HttpRequest.Builder request(String path) {
        return HttpRequest.newBuilder(URI.create("http://localhost:" + port + path));
    }

    private static HttpResponse<String> send(HttpRequest.Builder request) throws IOException, InterruptedException {
        try (var client = HttpClient.newHttpClient()) {
            return client.send(request.build(), HttpResponse.BodyHandlers.ofString());
        }
    }
}
```

The first test logs one `WARN`, the one of the filter: it is expected.
Its token is a header that says `RS256`, empty claims and a signature that
is not one. With `jwk-set-uri` the service reads the token before the keys
of the issuer: a text that is not a signed token, such as `a.b.c`, or one
with another algorithm, is a `401` there and never needs the keys.

If the project sets `jwk-set-uri`, the test sets it too, to an address
where nobody listens:

```java
properties = {"spring.security.oauth2.resourceserver.jwt.issuer-uri=http://localhost:1/realms/nobody",
        "spring.security.oauth2.resourceserver.jwt.jwk-set-uri=http://localhost:1/keys"})
```

Otherwise, when the project's own address answers during the tests, the
keys are read and the test gets a `401`. The listing covers the metadata
of the issuer that cannot be read; this form, the keys. In a project
without `jwk-set-uri`, leave the listing as it is.

### Keycloak in the tests

Create `src/test/java/<base package path>/KeycloakTestConfiguration.java`.
It is separate from `TestcontainersConfiguration` so that only the tests
that send real tokens start Keycloak:

```java
package <base package>;

import java.time.Duration;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.DynamicPropertyRegistrar;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.utility.MountableFile;

/**
 * Keycloak with the realm of {@code src/test/resources/keycloak}, the same one compose imports. The application
 * validates tokens against it. Only tests that send real tokens import this class.
 */
@TestConfiguration(proxyBeanMethods = false)
public class KeycloakTestConfiguration {

    static final String REALM = "<project>";

    @Bean
    GenericContainer<?> keycloak() {
        return new GenericContainer<>("quay.io/keycloak/keycloak:26.8.2")
                .withCommand("start-dev", "--import-realm")
                .withCopyFileToContainer(MountableFile.forClasspathResource("keycloak/" + REALM + "-realm.json"),
                        "/opt/keycloak/data/import/" + REALM + "-realm.json")
                .withExposedPorts(8080)
                .waitingFor(Wait.forHttp("/realms/" + REALM).withStartupTimeout(Duration.ofMinutes(5)));
    }

    @Bean
    DynamicPropertyRegistrar keycloakIssuer(@Qualifier("keycloak") GenericContainer<?> keycloak) {
        return registry -> registry.add("spring.security.oauth2.resourceserver.jwt.issuer-uri",
                () -> issuerUri(keycloak));
    }

    @Bean
    AccessTokens accessTokens(@Qualifier("keycloak") GenericContainer<?> keycloak) {
        return new AccessTokens(keycloak);
    }

    static String issuerUri(GenericContainer<?> keycloak) {
        return "http://%s:%d/realms/%s".formatted(keycloak.getHost(), keycloak.getMappedPort(8080), REALM);
    }
}
```

The tag of the listing is the default one. Use the project's if it has
another: *A project's own versions* in
[java/versions.md](java/versions.md). The `testcontainers-keycloak`
library is not needed: the realm import does the setup. The timeout is
longer than the 60 seconds of Testcontainers, which Keycloak may need on
a loaded machine; the test goes on as soon as the realm answers. The
`@Qualifier` matters: a container of `TestcontainersConfiguration`, such
as a broker, is a `GenericContainer` too, so tests never inject the
container itself; they inject `AccessTokens`.

Create `AccessTokens.java` in the same package. The class and `bearer`
are `public`, like `KeycloakTestConfiguration`, because an end-to-end
test may live in another package (the test of one module of a
`modular-monolith`):

```java
package <base package>;

import org.springframework.http.MediaType;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.RestClient;
import org.testcontainers.containers.GenericContainer;
import tools.jackson.databind.JsonNode;

/**
 * Gets tokens from the Keycloak test container for the users of the test realm.
 */
public final class AccessTokens {

    private final RestClient client;

    AccessTokens(GenericContainer<?> keycloak) {
        this.client = RestClient.create(KeycloakTestConfiguration.issuerUri(keycloak));
    }

    /** An access token. The user's password is the username, as in the realm file. */
    public String bearer(String username) {
        return token(username, "access_token");
    }

    /** An ID token: it is for the client that signed the user in, so its audience is not this service. */
    public String idToken(String username) {
        return token(username, "id_token");
    }

    private String token(String username, String kind) {
        var form = new LinkedMultiValueMap<String, String>();
        form.add("grant_type", "password");
        form.add("client_id", KeycloakTestConfiguration.REALM + "-cli");
        form.add("scope", "openid");
        form.add("username", username);
        form.add("password", username);
        var token = client.post().uri("/protocol/openid-connect/token")
                .contentType(MediaType.APPLICATION_FORM_URLENCODED).body(form).retrieve().body(JsonNode.class);
        return "Bearer " + token.get(kind).asString();
    }
}
```

If `TestApplication` exists (it comes with `persistence`), add the
configuration to it so a local run validates tokens too:

```java
SpringApplication.from(Application::main)
        .with(TestcontainersConfiguration.class, KeycloakTestConfiguration.class).run(args);
```

### End-to-end tests

Every `@SpringBootTest` that calls the API (the end-to-end test of
`add-rest-api`) now needs real tokens:

```java
@SpringBootTest
@AutoConfigureMockMvc
@Import({TestcontainersConfiguration.class, KeycloakTestConfiguration.class})
class ShopApiIntegrationTest {

    @Autowired
    MockMvcTester mvc;

    @Autowired
    AccessTokens tokens;

    private String manager;
    private String user;

    @BeforeEach
    void getTokens() {
        manager = tokens.bearer("inventory-manager");
        user = tokens.bearer("user");
    }
```

and each request sends one with
`.header(HttpHeaders.AUTHORIZATION, user)`, the role's user where the
operation needs a role. Without `persistence`, import only
`KeycloakTestConfiguration`. The tests stay in the package they are in:
one outside the base package imports `KeycloakTestConfiguration` and
`AccessTokens` from it, like `TestcontainersConfiguration`.

Add `ApiSecurityIntegrationTest` next to it, with the same annotations,
fields and `@BeforeEach`, so that Spring reuses the application context
and its containers. It does so only when the two classes are configured
the same way. If the existing test has something of its own (properties,
a `@DynamicPropertySource`, a `@MockitoBean`, a `webEnvironment` with a
real port), do not write a second class: put these tests in the
existing one, with the client it already uses. A second class would start
another application with every container again, Keycloak included.

```java
@Test
void theApiNeedsAValidToken() {
    assertThat(mvc.get().uri("/stock/{sku}", "MUG-1")).hasStatus(HttpStatus.UNAUTHORIZED)
            .hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
    assertThat(mvc.get().uri("/stock/{sku}", "MUG-1").header(HttpHeaders.AUTHORIZATION, "Bearer not-a-token"))
            .hasStatus(HttpStatus.UNAUTHORIZED);
}

@Test
void aTokenIssuedForSomethingElseIsRefused() {
    assertThat(mvc.get().uri("/stock/{sku}", "MUG-1").header(HttpHeaders.AUTHORIZATION, tokens.idToken("user")))
            .hasStatus(HttpStatus.UNAUTHORIZED).hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
}

@Test
void anOperationThatNeedsARoleRefusesATokenWithoutIt() {
    assertThat(mvc.put().uri("/stock/{sku}", "MUG-1").header(HttpHeaders.AUTHORIZATION, user)
            .contentType(MediaType.APPLICATION_JSON).content("{\"onHand\": 5}"))
            .hasStatus(HttpStatus.FORBIDDEN).hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
    assertThat(mvc.put().uri("/stock/{sku}", "MUG-1").header(HttpHeaders.AUTHORIZATION, manager)
            .contentType(MediaType.APPLICATION_JSON).content("{\"onHand\": 5}"))
            .hasStatusOk();
}
```

With an open operation, one more:

```java
@Test
void anOpenOperationNeedsNoTokenButRefusesOneThatIsNotValid() {
    assertThat(mvc.get().uri("/stock/{sku}/availability", "MUG-1")).hasStatusOk();
    assertThat(mvc.get().uri("/stock/{sku}/availability", "MUG-1")
            .header(HttpHeaders.AUTHORIZATION, "Bearer not-a-token")).hasStatus(HttpStatus.UNAUTHORIZED);
}
```

Use one real operation of the contract in each test. With no roles,
replace the last test with one that sends `user`'s token to an
operation and gets past security (any status but 401 and 403), so a
real token is proven to be accepted. If the contract has no operation
yet, use a path that does not exist, such as `/no-such-resource`: 401
without a token, 404 with one. The health probes need no token; the test of
the `observability` add-on proves it.

This is the only test that proves the issuer, the signature, the audience
and the claim mapping; the web tests trust `jwt()`.

## 8. Base `layered`

The whole section was built, with the audience, `SecurityErrorsTest`,
`Caller` and an open operation.

| Piece | Package |
|---|---|
| `<security package>` | `<base package>.config` |
| Role checks | Controller methods in `<base package>.controller` |
| `<caller package>` | `<base package>.controller` |
| Web tests | `src/test/java/<base package path>/controller/` |

Append to `ArchitectureTest`, reusing its constants:

```java
@ArchTest
static final ArchRule spring_security_is_only_used_by_controllers_and_configuration =
        noClasses().that().resideOutsideOfPackages(CONTROLLER, CONFIG)
                .should().dependOnClassesThat().resideInAPackage("org.springframework.security..")
                .allowEmptyShould(true);
```

## 9. Base `hexagonal`

Package names depend on the manifest's `naming`; use the table in
[java/layouts.md](java/layouts.md).

| Piece | Package |
|---|---|
| `<security package>` | `<configuration package>` |
| Role checks | Controller methods in `<inbound adapters>.rest` |
| `<caller package>` | `<inbound adapters>.rest` |
| Web tests | The matching test package of the REST adapter |

The domain and the application ring stay free of Spring Security: a use
case never checks a role. Append to `ArchitectureTest`, reusing its
`REST_ADAPTER` and `CONFIG` constants:

```java
@ArchTest
static final ArchRule spring_security_is_only_used_by_the_rest_adapter_and_configuration =
        noClasses().that().resideOutsideOfPackages(REST_ADAPTER, CONFIG)
                .should().dependOnClassesThat().resideInAPackage("org.springframework.security..")
                .allowEmptyShould(true);
```

## 10. Base `vertical-slice`

| Piece | Package |
|---|---|
| `<security package>` | `<base package>.shared.security`, with a `package-info.java` |
| Role checks | `<Feature>Endpoint` methods |
| `<caller package>` | `<base package>.shared.security` |
| Web tests | The feature's test package |

Append to `ArchitectureTest`, with a constant
`SECURITY = "<base package>.shared.security.."`:

```java
@ArchTest
static final ArchRule spring_security_is_only_used_by_endpoints =
        noClasses().that().resideOutsideOfPackage(SECURITY).and().haveSimpleNameNotEndingWith("Endpoint")
                .should().dependOnClassesThat().resideInAPackage("org.springframework.security..")
                .allowEmptyShould(true);
```

Handlers never check roles: the endpoint does, before calling them.

## 11. Base `modular-monolith`

**Not built yet:** `Caller` in a hexagonal module and in an endpoint of a
vertical-slice one, and an open operation in a hexagonal or a layered
module. Hexagonal modules were built with the rest of this section. The
audience, the `503` and `SecurityErrorsTest` were built there by adding
them to a project that already had the add-on, not from its first
application. In such a project were also built a layered module, with
roles and data with an owner through `Caller`, and a vertical-slice one,
with roles and an open operation.

The project has one filter chain; each module states the roles of its
own operations. See [java/layouts.md](java/layouts.md) and horreo's
ADR 0010.

**Once for the project:**

1. Sections 1, 2 and 4 as they are.
2. Section 3 in `<base package>.shared.security`, with a
   `package-info.java` describing it. The shared module is open, so
   every module's tests may import `SecurityConfiguration`.
   `SecurityErrorsTest` goes in the same package of the test sources, and
   `Caller`, when an operation needs it, next to the configuration: it is
   one for every module.
3. `KeycloakTestConfiguration`, `AccessTokens` and
   `ApiSecurityIntegrationTest` in the base package of the test sources.
   Every end-to-end test gets tokens as section 7 says, where it is:
   one outside the base package imports the two classes from it.

**For each module the add-on is applied to:**

- Section 6 on the module's contract (`openapi/<module>.yaml`).
- Section 5 on the module's controllers or endpoints, with the realm
  roles that module needs. A path the module opens to everybody is listed
  in the one `SecurityConfiguration`, under a comment with the module's
  name.
- Section 7's web test changes in the module's test package.
- The architecture rule of the module's base section, appended to the
  module's `ArchitectureTest` with the module's packages. In a hexagonal
  module, Spring Security is used only by its REST adapter: the
  configuration lives in `shared`.

Role names are global to the realm. Prefix them with the module when
two modules could mean different things by the same word
(`inventory-manager`, not `manager`).

## 12. Compose

If `compose.yaml` exists, add the Keycloak service, the application's
environment entries and its `depends_on` entry from the Keycloak section
of [java/compose.md](java/compose.md), as one diff. If it does not
exist, write nothing; `add-container-setup` adds Keycloak when it reads
the manifest.

## 13. Build

```bash
./mvnw -B verify
```

Expected: the build passes with no new warnings but the one of
`SecurityErrorsTest`; the web tests assert 401
and 403 as problem details; the end-to-end tests get real tokens from
Keycloak in a container; `ArchitectureTest` passes with the new rule.

If Testcontainers reports that it cannot find a Docker environment, the
problem is the machine, not the project: tell the user that a container
runtime is needed for the end-to-end tests.

## Without Python

Only the manifest steps use Python; follow
[manifest.md](manifest.md) to validate and record the add-on by hand.
