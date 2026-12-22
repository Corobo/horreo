# 0031. A page of a list is an array too

Status: accepted

## Context

A list is a JSON array with everything that matches
([0021](0021-removals-load-first-and-lists-are-arrays.md)), which is right
only for sets that stay small. Paging was left out because none of the
bases had conventions for its parameters, limits and order. The
architecture rules keep Spring Data, and so `Pageable` and `Page`, out of
the services and of the application ring.

## Decision

**A list is paged only when the user asks for it.**

**The answer stays an array.** The request carries `page` (from 0) and
`size`, and a page with fewer elements than `size` is the last one. There
is no total and no link to the next page.

**The contract holds the limits**: `page` is 0 by default, with a maximum
of 1000000, and `size` 20, with a maximum of 100. Together they keep the
offset below 2147483647, the largest Hibernate takes. A value out of
range is a `400`, checked by the generated interface.

**The order is total.** The query orders by what the user asked for and
then by the id, so that rows with the same value keep their place between
two requests.

**The application passes plain numbers.** The query takes `int page` and
`int size`, and the Spring Data repository has one JPQL query with `limit`
and `offset`. An optional filter is `null` when it is not given, and the
query leaves it out.

## Consequences

- One response shape for every list, and one mapping in every base.
- When the last page is full, the client asks for one more and gets `[]`.
- A total can be added later as a header without breaking a client.
- A row inserted or removed between two requests moves the ones after it,
  so a client can see one twice or miss one. A far page also costs what
  all the pages before it cost.
- A list already published in full stays as it is: paged, it would give
  its clients fewer elements without an error. The paged one is another
  operation, on a path of its own.

## Alternatives considered

- **A page object** (`items`, `total`): a second shape for lists, and a
  count of the whole set in every request, which few callers use.
- **A cursor** (the last value and id seen): it does not skip rows and
  costs the same on every page, but the client cannot jump to a page, and
  every order needs a condition of its own. For large sets it is the one
  to add next.
- **`Pageable` in the ports and services**: it ties them to Spring Data,
  which the architecture rules refuse.
