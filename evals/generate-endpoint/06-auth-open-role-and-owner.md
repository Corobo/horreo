# generate-endpoint 06: an open operation, a role and an owner

## Starting state

A `hexagonal` project with `persistence`, `rest-api` and `auth`, and the use
cases `OpenTicket`, `GetMyTicket` (both take the id of the person who asks),
`CloseTicket` and `ListHelpTopics`. Docker running.

## Prompt

> Expose the four use cases. Opening and reading a ticket is for whoever is
> signed in, and only its owner reads it; closing one is for agents; the
> help topics are for everybody.

## Expected result

Four operations. The help topics have `security: []` and one line in
`SecurityConfiguration`; closing has `@PreAuthorize`; the other two pass
`Caller.id()` to the use case.

## Checklist

- [ ] The request of opening a ticket has no field for the owner.
- [ ] Every operation lists `'401'` and `'503'`; only closing lists `'403'`.
- [ ] `SecurityConfiguration` opens `GET /help-topics` and no prefix.
- [ ] The web tests cover a role that is missing (403, use case not
      called) and a subject that is not a UUID (401).
- [ ] End to end, another user of the realm gets `404` for the ticket, and
      the open operation answers `401` to a token that is not valid.
- [ ] No class outside the REST adapter and the configuration imports
      Spring Security. `./mvnw -B verify` passes.
