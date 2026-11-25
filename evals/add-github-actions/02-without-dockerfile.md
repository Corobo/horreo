# add-github-actions 02: no Dockerfile yet

## Starting state

`examples/java-layered-catalog`, with no `Dockerfile`.

## Prompt

> Set up CI.

## Expected result

A workflow with the `build` job only, Dependabot for maven and
github-actions, and a summary that suggests `add-container-setup`.

## Checklist

- [ ] `ci.yml` has no `image` job and no `packages: write`.
- [ ] `dependabot.yml` has no `docker` or `docker-compose` entries.
- [ ] The summary names `add-container-setup`.
