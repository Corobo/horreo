# 0035. The token of the caller is forwarded by the client that needs it, and only with a caller

Status: accepted. Extends
[ADR 0032](0032-calls-to-other-services-are-a-generated-adapter.md); the
rest of that record stands.

## Context

A service often asks another one something on behalf of whoever is
calling: what this person may spend, which files they may see. The other
service then wants the token of that person, not a key of the service.
ADR 0032 left it out, so people wrote it by hand, usually as an
interceptor for every client that sends the call without credentials when
there is no token.

The token is held by Spring Security, which `add-auth` keeps in the HTTP
adapter and the configuration
([ADR 0015](0015-jwt-resource-server-and-how-security-is-tested.md)). The
class that calls is in neither.

## Decision

**Two pieces.** `CallerToken`, an interface with one method, says what a
client needs. `SecurityContextCallerToken` reads the token that Spring
Security validated. The interface lives with the clients in `hexagonal`
and `layered`, and in `shared.security` in `vertical-slice`, where a
feature may use `shared` and not the other way round. The implementation
lives where `add-auth` put the security configuration. No architecture
rule changes, and Spring Security in a client still breaks the build.

**Each client asks for it.** The token goes only to the systems the user
named. Nothing is added to the shared builder, because whoever receives
the token can use it as the caller.

**Without a caller, nothing is sent.** The token is read before the
request and outside the code that turns every failure into unavailable.
A listener, a job, a request without a token or a thread of its own gets
an `IllegalStateException` that says so. It is an error of the project,
so the API answers 500. The skill also refuses the combination before
writing it, when it can see it.

**A 401 or a 403 is a refusal**, like the other 4xx: the same token gets
the same answer. The project's own API answers 502 and never its own 401,
because the token of its client is good there.

**The client puts the token only in the header.** The messages of its
exceptions carry the status, as before. A test looks for the token in
what the client logs and in the stack traces of what it raises.

**Forwarding only.** No exchange, no renewal, no cache, no retry.

## Consequences

- The other service must accept the token: the same issuer, and its own
  name in the audience next to the one of this service, because each one
  checks its own
  ([ADR 0034](0034-who-may-call-and-who-is-calling.md)). The build cannot
  see it, so the reference and the summary say it.
- The other service, and whoever reads its traffic, can act as the caller
  until the token expires. That is acceptable inside one organisation and
  not with a third party.
- A system that sends the token back in an answer that cannot be read
  can put part of it out of the header: the exception of Jackson, which is
  the cause of the failure, can quote the answer, and with `observability`
  the span of the call records it. The beginning of a token was seen in a
  span that way. The reference says it; the exception still reaches the
  span.
- Work that is left for later cannot use it: storing the token would keep
  a credential that expires. It needs credentials of the service itself,
  which are not built.
- An end-to-end test needs a stub, a real token and one application
  context, so it goes in the class of the API's end-to-end tests.
- Forgetting the token in a second operation of the same client compiles.
  The test of the header, one per operation, is what notices.

## Alternatives considered

- **A `ClientHttpRequestInterceptor`.** It adds the token without a word
  in each operation, but it runs inside the request: a missing caller
  would leave the client as unavailable, which invites another attempt.
- **Spring Security's `ServletBearerExchangeFilterFunction`.** It is for
  `WebClient`, and sends the call without the header when there is no
  token.
- **The token as an argument of the port.** The application ring would
  carry a credential it does nothing with, and every use case in between.
- **Spring Security in the clients' package.** The rule of `add-auth`
  would open for a whole package to save one interface.
- **An exception of its own for 401 and 403.** No use case can do anything
  different with it. A 403 with a meaning in the contract gets one
  already.
- **Token exchange (RFC 8693).** It gives the other service a token of its
  own, which is better between parties that trust each other less. It
  needs the provider's support and a client registration.
