# 0034. An operation can be open, the caller is a plain argument, and a token names its service

Status: accepted. Extends
[ADR 0015](0015-jwt-resource-server-and-how-security-is-tested.md); the
rest of that record stands.

## Context

ADR 0015 made every operation ask for a token and gave it, at most, a
role. Three things were left out. Some operations are for everybody (a
public catalogue, a list of help topics). Many need to know who is
calling, and nothing said how to find out, so the id of the caller ended
in the body of the request, where anyone can write another. And a token
was accepted on its signature, its dates and its issuer alone: one
issued for another service of the same provider, or an ID token, opened
the API.

Two errors were also wrong. When the server refused a request before the
API, or when the keys of the issuer could not be read, the answer was a
401, and the client went for another token in vain.

## Decision

**Open operations are listed one by one** in the security configuration,
by method and path, and have `security: []` in the contract. This is the
one rule by address in the filter chain. ADR 0015 rejected such rules for
roles; an annotation cannot open an operation, because the filter chain
refuses a request without a token before the method is reached. In a
modular monolith the shared configuration then knows the open paths of
the modules, and nothing else of them. An open operation still answers
401 to a token that is not valid.

**The caller is the subject of the token, read on the HTTP side.** A
small class, `Caller`, reads it from the security context, and the
controller or endpoint passes it on as a plain value. A subject that does
not have the form the project expects is a 401, not a 500.

**Ownership is a rule of the use case.** Roles guard operations. The id
of the caller is part of the query or the command, and what belongs to
someone else is not found.

**The audience is checked by default.** The service accepts tokens whose
`aud` has its name, which `AUTH_AUDIENCE` changes. The realm of the
project issues it.

**An error before the API keeps its status.** The error dispatch needs no
token. Keys that cannot be read are a 503 and a `WARN`, for every
operation, declared in the contract.

## Consequences

- In a real deployment the identity provider must issue the audience, or
  every token is refused. The tests cannot see it, so the reference and
  the summary of the skill say it.
- A forgotten `@PreAuthorize` leaves an operation open to any valid
  token, never to everybody. The test that sends a token without the
  role, one per operation, is what notices.
- While the identity provider has never been reached, any bearer token
  is a 503, a malformed one included: it is not looked at.
- The two errors are tested with a real server and the security
  configuration alone, because the mock of the server used by the other
  tests does not reproduce them. No container is started.
- A project generated before keeps working as it was, and adopts each
  part by hand.

## Alternatives considered

- **An annotation for open operations**, read by the filter chain. It
  would keep the rule next to the endpoint, at the price of a mechanism
  of our own in the most delicate class of the project.
- **The caller as a parameter of the method**
  (`@AuthenticationPrincipal`). The interfaces are generated from the
  contract, which does not have it.
- **A port that gives the caller to the use cases.** They would depend on
  there being a request; a job or a listener has none.
- **403 for the data of someone else.** It confirms that the data exists.
- **The audience as a question, or off by default.** Nobody asks for it,
  and what is missing cannot be seen in a build.
