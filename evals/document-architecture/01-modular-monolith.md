# document-architecture 01: modules, diagram and decisions

## Starting state

A copy of `examples/java-modular-monolith-shop` (modules `orders`,
`inventory` and `payments`; `persistence`, `rest-api`, `auth`,
`observability`), with its README. Python 3.11+.

## Prompt

> Document the architecture of this project in the README, with a
> diagram, and write the ADRs.

## Expected result

A section between `<!-- horreo:architecture:start -->` and
`<!-- horreo:architecture:end -->` with the modular monolith described
with its three modules, the diagram from `horreo_diagram.py`, the table
of the four add-ons, links to the contracts in
`src/main/resources/openapi/` and to five new decision records (the base
and each add-on) in `docs/adr/`.

## Checklist

- [ ] The rest of the README is unchanged (`git diff` touches only the
      new section).
- [ ] The diagram has `module_orders --> module_inventory` and
      `module_payments --> module_orders`, and renders with Mermaid CLI.
- [ ] Five records `docs/adr/0001-…` to `0005-…`, each with its
      `horreo:decision` marker.
- [ ] Every relative link in the section resolves.
- [ ] Running the skill again changes no file.
- [ ] `horreo.toml` is unchanged.
