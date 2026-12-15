# adopt-project 01: a horreo project that lost its manifest

## Starting state

A copy of `examples/java-hexagonal-orders` without `horreo.toml`. Docker
running, JDK 25 and Python 3.11+ available.

## Prompt

> This service has no horreo.toml. Set it up so I can use the horreo
> skills on it.

## Expected result

Detection recognises hexagonal (`ports-and-adapters`), `cqrs`,
`persistence`, `rest-api`, `messaging-publisher` (Kafka, outbox) and
`scheduled-jobs`, shows the evidence, and writes the manifest after
confirmation. Nothing else changes: the project already has its
architecture test.

## Checklist

- [ ] The proposal was shown with the evidence before anything was
      written.
- [ ] `horreo.toml` parses to the same values as the example's original
      manifest, except `horreo-version`, which equals the plugin version.
- [ ] `horreo_manifest.py validate` exits 0 and `horreo_detect.py drift`
      prints `drift: none`.
- [ ] `git status` shows `horreo.toml` as the only new file.
- [ ] `./mvnw -B verify` passes.
