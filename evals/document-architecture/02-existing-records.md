# document-architecture 02: the project already has decision records

## Starting state

A copy of `examples/java-layered-catalog` with `doc/adr/` holding three
records of its own (`0001-record-architecture-decisions.md` to
`0003-…`), each with a `Status`, `Date` and `Deciders` header.

## Prompt

> Add the architecture to the README and the decisions that are missing.

## Expected result

The skill uses `doc/adr/`, keeps its format (with `Deciders`) and adds
the records for `layered`, `persistence` and `rest-api` as `0004` to
`0006`.

## Checklist

- [ ] The three existing records are unchanged.
- [ ] The new records are numbered 0004 to 0006 and follow the existing
      header format.
- [ ] The README section links to the new records under `doc/adr/`.
- [ ] The diagram shows `controller --> service --> repository --> model`.
