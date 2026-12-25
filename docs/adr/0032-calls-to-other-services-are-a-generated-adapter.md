# 0032. A call to another service is a generated adapter, made outside transactions

Status: accepted

## Context

Almost every backend asks something of another system over HTTP, and
horreo had no way to write it. The layouts had a place for it (an
outbound adapter) and `use-case-wiring.md` mentioned "a client of another
service", but the rule that `add-rest-api` writes forbids
`org.springframework.web` outside the inbound adapter, so the first
`RestClient` broke the build. What people write by hand usually lacks a
limit of time, lets the exceptions of the HTTP library reach the use
case, and runs inside the transaction of the operation.

## Decision

**A generator and not an add-on.** `generate-http-client` is used once
per operation, needs no choice for the whole project and leaves nothing
that another skill must find in `horreo.toml`
([0012](0012-generators-follow-the-manifest.md)). No manifest changes.

**`RestClient`, from the builder Spring Boot configures**, over the
JDK's client. It is in Spring Boot's own starter and carries the tracing
of `observability`. The JDK client is named in the code: Spring's
adapter for it applies the read timeout to the whole answer, until the
body has been read. With `HttpURLConnection`, an answer that sent a byte
now and then went on for 8 seconds with a limit of 1. No redirect is
followed, and an answer is read up to 1 MB, after which the download
stops.

**The caller sees two exceptions.** Refused (the other system said no) and
unavailable (no usable answer, whatever the reason); not found is an
empty result. Whatever else fails inside the adapter, the mapping
included, leaves as unavailable with its cause.

**No retry.** Only the caller knows whether repeating is safe, and the
reference says when it is. The JDK client repeats a GET or a HEAD once by
itself when the connection is cut before an answer, has no setting
against it, and does not repeat a POST, a PUT, a PATCH or a DELETE
(counted at a socket). `HttpURLConnection` repeats the GET too, and also
the DELETE, so changing to it would be worse. It is documented instead.

**The call is made outside any transaction.** One use case asks, without
a transaction, and calls another that stores, with its own. In a service
or a handler the second half is a `TransactionTemplate`, because a
`@Transactional` method called from its own class gets no transaction.
The generated test has a pool of one connection, which the other system
asks for in the middle of the call; with the call inside the transaction
it fails.

**The architecture rule opens for one package and one library.** The
rule of `add-rest-api` leaves out the package of the clients (in
`vertical-slice`, the classes named `…Client`), and a second rule allows
them `org.springframework.web.client` and `org.springframework.web.util`
(the builder of addresses) and nothing else of
`org.springframework.web`. A project that has the old rule gets the
change as a diff to confirm. A `RestClient` in a use case or in another
adapter, and a web annotation in a client, still break the build.

**A layered project gets a package `client`**, used by `service` only.
The detector and the diagram know it.

## Consequences

- The two halves are not atomic: what the call found may have changed
  when it is stored, so the second half checks its rules again.
- After an unavailable on a call that changes something, nobody knows
  whether it was done. The port says so.
- The listener of a broker runs its work in one transaction with the
  inbox, so the call does not go there. Storing the pending work and
  calling from a job is the way, and it is written by hand.
- Nothing compares the fields read with the other service's contract in
  the build. A missing field ends as unavailable, with its name in the
  cause.
- Forwarding the caller's token came later
  ([0035](0035-the-token-of-the-caller-is-forwarded-by-the-client-that-needs-it.md)).
  OAuth 2.0 credentials of the service itself are not built.

## Alternatives considered

- **An `@HttpExchange` interface.** Less code for a client of many
  operations. The interface needs `org.springframework.web.service` and,
  for its parameters, `org.springframework.web.bind.annotation`, which is
  the package of the controllers, so the rule would have to open much
  more; the statuses still have to be mapped on the `RestClient` behind
  it, and there is no place to limit how much is read.
- **Letting every outbound adapter use `org.springframework.web.client`.**
  The same diff, and the persistence adapter could call a service.
- **A client generated from the other service's OpenAPI document.** It
  brings every operation and every field, and breaks when one that nobody
  reads changes.
- **Resilience4j or Spring's `@Retryable`.** A retry and a circuit
  breaker are decisions about one dependency, not a default.
- **The timeouts in `spring.http.clients`.** They are for the whole
  application, and the client that applies them depends on what is on the
  classpath.
