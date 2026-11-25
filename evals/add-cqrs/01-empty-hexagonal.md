# add-cqrs 01: structure before any code

## Starting state

A freshly scaffolded `hexagonal` project with no add-ons.

## Prompt

> Set this service up with CQRS.

## Expected result

The agent creates the `command` and `query` sub-packages of inbound ports
and use cases and `port.out.query`, with package descriptions, and appends
three rules.

## Checklist

- [ ] `horreo_manifest.py has-addon cqrs` exits 0.
- [ ] The five new packages each have a `package-info.java`.
- [ ] A query port that returns a domain type makes
      `query_ports_expose_only_views_and_jdk_types` fail.
- [ ] `./mvnw -B verify` passes.
